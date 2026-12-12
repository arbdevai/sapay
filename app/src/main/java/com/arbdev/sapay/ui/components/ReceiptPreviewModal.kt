package com.arbdev.sapay.ui.components

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.data.model.ReceiptStatus
import com.arbdev.sapay.data.model.StoreConfig
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.util.FormatUtil
import com.arbdev.sapay.ui.util.ReceiptRenderUtil
import com.arbdev.sapay.ui.util.ThermalPrinterUtil
import kotlinx.coroutines.launch
import java.io.File

private enum class PrintState { IDLE, PRINTING, SUCCESS, ERROR }

/**
 * Bottom sheet Struk: kartu kertas ringkas label/nilai, status baris biasa
 * di bawah Metode, printer tersimpan untuk cetak langsung, biaya admin
 * yang bisa diedit, dan kirim WhatsApp teks/gambar.
 */
@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptPreviewModal(
    receiptData: ReceiptData,
    storeConfig: StoreConfig,
    onDismiss: () -> Unit,
    onSaveStoreConfig: (StoreConfig) -> Unit,
    onShowNotification: (String, NotificationType) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val permissionGate = rememberBluetoothPermissionGate()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showPrinterDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var printAfterChoosingPrinter by remember { mutableStateOf(false) }

    var currentAdminFee by remember(storeConfig.customAdminFee) {
        mutableStateOf(storeConfig.customAdminFee)
    }
    var isEditingAdminFee by remember { mutableStateOf(false) }
    var adminFeeInput by remember { mutableStateOf(currentAdminFee.toInt().toString()) }

    var printState by remember { mutableStateOf(PrintState.IDLE) }
    var printMessage by remember { mutableStateOf("") }
    var permissionDenied by remember { mutableStateOf(false) }
    var hasPrinted by remember { mutableStateOf(false) }

    val paperWidthMm = if (storeConfig.paperWidthMm >= 80) 80 else 58

    val currentReceipt = remember(receiptData, storeConfig, currentAdminFee, hasPrinted) {
        receiptData.copy(
            storeName = storeConfig.storeName,
            storeAddress = storeConfig.storeAddress,
            storePhone = storeConfig.storePhone,
            storeLogoPath = storeConfig.storeLogoUri,
            footerMessage = storeConfig.storeFooter,
            customAdminFee = currentAdminFee,
            totalAmount = receiptData.packageAmount + receiptData.channelFee + currentAdminFee,
            isCopy = hasPrinted
        )
    }

    fun doPrint(device: BluetoothDevice) {
        if (printState == PrintState.PRINTING) return
        printState = PrintState.PRINTING
        printMessage = ""
        permissionDenied = false
        coroutineScope.launch {
            val result = ThermalPrinterUtil.printReceipt(
                context = context,
                device = device,
                data = currentReceipt,
                paperWidthMm = paperWidthMm
            )
            if (result.isSuccess) {
                hasPrinted = true
                printState = PrintState.SUCCESS
                printMessage = "Data struk terkirim ke printer. Periksa kertas keluar dengan benar."
                onSaveStoreConfig(
                    storeConfig.copy(
                        printerMac = device.address,
                        printerName = device.name,
                        customAdminFee = currentAdminFee
                    )
                )
            } else {
                printState = PrintState.ERROR
                printMessage = result.exceptionOrNull()?.message
                    ?: "Gagal mencetak. Pastikan printer menyala, kertas terisi, dan HP dekat printer."
            }
        }
    }

    fun onPrintClick() {
        if (printState == PrintState.PRINTING) return
        permissionGate.request(
            onGranted = {
                permissionDenied = false
                val saved = ThermalPrinterUtil.findBondedPrinter(context, storeConfig.printerMac)
                if (saved != null) {
                    doPrint(saved)
                } else {
                    printAfterChoosingPrinter = true
                    showPrinterDialog = true
                    if (!storeConfig.printerMac.isNullOrBlank()) {
                        printState = PrintState.ERROR
                        printMessage = "Printer tersimpan tidak ditemukan. Pilih printer lain di bawah ini."
                    }
                }
            },
            onDenied = {
                permissionDenied = true
                printState = PrintState.ERROR
                printMessage = "Izin Bluetooth belum diberikan, jadi SaPay tidak bisa " +
                    "terhubung ke printer. Berikan izin Bluetooth lalu coba lagi."
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundLight,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 16.dp)
        ) {
            // Kepala: judul + pengaturan + tutup, tanpa chip status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Struk Pembayaran",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Pengaturan struk dan printer",
                        tint = PrimaryBlue,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup struk",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Area gulir: kartu kertas + biaya admin + printer + status cetak
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                ReceiptPaperPreview(data = currentReceipt)

                Spacer(modifier = Modifier.height(12.dp))

                // Biaya admin toko, bisa diedit inline
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Biaya Admin Toko",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Di luar tagihan Starlite",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = FormatUtil.formatRupiah(currentAdminFee),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            IconButton(
                                onClick = {
                                    isEditingAdminFee = !isEditingAdminFee
                                    adminFeeInput = currentAdminFee.toInt().toString()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Ubah biaya admin toko",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (isEditingAdminFee) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = adminFeeInput,
                                    onValueChange = { input ->
                                        adminFeeInput = input.filter { it.isDigit() }
                                    },
                                    prefix = {
                                        Text("Rp ", style = MaterialTheme.typography.bodyMedium)
                                    },
                                    label = {
                                        Text(
                                            "Biaya admin toko",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PrimaryBlue,
                                        unfocusedBorderColor = BorderColor,
                                        focusedContainerColor = CardSurface,
                                        unfocusedContainerColor = CardSurface
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val newFee = adminFeeInput.toDoubleOrNull() ?: 0.0
                                        currentAdminFee = newFee
                                        isEditingAdminFee = false
                                        onSaveStoreConfig(storeConfig.copy(customAdminFee = newFee))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Text(
                                        text = "Simpan",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Baris printer tersimpan, teks biasa tanpa ikon/dot
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, BorderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = storeConfig.printerName?.takeIf { it.isNotBlank() }
                                    ?: if (storeConfig.printerMac.isNullOrBlank()) {
                                        "Belum pilih printer"
                                    } else {
                                        "Printer tersimpan"
                                    },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (storeConfig.printerMac.isNullOrBlank()) {
                                    "Kertas ${paperWidthMm} mm"
                                } else {
                                    "Kertas ${paperWidthMm} mm \u00b7 tersimpan"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        TextButton(
                            onClick = {
                                printAfterChoosingPrinter = false
                                showPrinterDialog = true
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (storeConfig.printerMac.isNullOrBlank()) "Pilih" else "Ganti",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                        }
                    }
                }

                if (printState == PrintState.SUCCESS || printState == PrintState.ERROR) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val success = printState == PrintState.SUCCESS
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (success) SuccessGreenLight else ErrorRedLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (success) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = if (success) SuccessGreen else ErrorRed,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = printMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (success) SuccessGreen else ErrorRed,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (permissionDenied) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { openAppSettings(context) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    Text(
                                        text = "Buka Pengaturan Aplikasi",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Tombol utama sticky + WhatsApp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Button(
                    onClick = { onPrintClick() },
                    enabled = printState != PrintState.PRINTING,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    when (printState) {
                        PrintState.PRINTING -> {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Mengirim ke printer...",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        PrintState.SUCCESS -> {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cetak Lagi (Salinan)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        PrintState.ERROR -> {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Coba Cetak Lagi",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        PrintState.IDLE -> {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cetak Struk",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            ReceiptRenderUtil.shareReceiptAsText(context, currentReceipt)
                            onShowNotification(
                                "Membagikan struk teks ke WhatsApp",
                                NotificationType.INFO
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "WA Teks",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val result = ReceiptRenderUtil.shareReceiptAsImage(
                                context,
                                currentReceipt,
                                paperWidthMm
                            )
                            if (result.isSuccess) {
                                onShowNotification(
                                    "Membagikan gambar struk ke WhatsApp",
                                    NotificationType.INFO
                                )
                            } else {
                                onShowNotification(
                                    result.exceptionOrNull()?.message
                                        ?: "Gagal membagikan gambar struk",
                                    NotificationType.ERROR
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "WA Gambar",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }

    if (showPrinterDialog) {
        PrinterSelectionDialog(
            selectedMac = storeConfig.printerMac,
            paperWidthMm = paperWidthMm,
            confirmLabel = if (printAfterChoosingPrinter) "Cetak ke Printer Ini" else "Jadikan Printer Default",
            onDismiss = {
                showPrinterDialog = false
                printAfterChoosingPrinter = false
            },
            onPrinterSelected = { device ->
                showPrinterDialog = false
                onSaveStoreConfig(
                    storeConfig.copy(
                        printerMac = device.address,
                        printerName = device.name,
                        customAdminFee = currentAdminFee
                    )
                )
                if (printAfterChoosingPrinter) {
                    printAfterChoosingPrinter = false
                    doPrint(device)
                } else {
                    onShowNotification(
                        "Printer default disimpan: ${device.name ?: "Printer Bluetooth"}",
                        NotificationType.SUCCESS
                    )
                }
            }
        )
    }

    if (showSettingsDialog) {
        ReceiptSettingsDialog(
            initialConfig = storeConfig.copy(customAdminFee = currentAdminFee),
            onDismiss = { showSettingsDialog = false },
            onSave = { newConfig ->
                showSettingsDialog = false
                currentAdminFee = newConfig.customAdminFee
                onSaveStoreConfig(newConfig)
                onShowNotification("Pengaturan struk disimpan", NotificationType.SUCCESS)
            }
        )
    }
}

/**
 * Kartu kertas: label abu, nilai hitam, ukuran normal. Status adalah baris
 * biasa di bawah Metode. Hanya nominal total yang besar.
 */
@Composable
private fun ReceiptPaperPreview(data: ReceiptData) {
    val status = data.receiptStatus
    val statusColor = when (status) {
        ReceiptStatus.LUNAS -> SuccessGreen
        ReceiptStatus.MENUNGGU -> OnAccentOrangeLight
        ReceiptStatus.KEDALUWARSA -> ErrorRed
    }
    val logoBitmap = remember(data.storeLogoPath) {
        data.storeLogoPath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            } catch (_: Exception) {
                null
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, BorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            if (logoBitmap != null) {
                Image(
                    bitmap = logoBitmap.asImageBitmap(),
                    contentDescription = "Logo toko",
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (data.isCopy) {
                Text(
                    text = "SALINAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = data.storeName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (data.storeAddress.isNotBlank()) {
                Text(
                    text = data.storeAddress,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (data.storePhone.isNotBlank() && data.storePhone != "-") {
                Text(
                    text = "Telp: ${data.storePhone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            PaperDivider()
            Text(
                text = status.titleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryBlue,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            PaperDivider()

            if (data.paymentDate.isNotBlank() && data.paymentDate != "-") {
                PaperRow("Waktu", data.paymentDate)
            }
            if (data.trxCode.isNotBlank()) PaperRow("No. Transaksi", data.trxCode)
            if (data.paymentMethod.isNotBlank()) PaperRow("Metode", data.paymentMethod)
            PaperRow("Status", status.statusLabel, valueColor = statusColor, boldValue = true)

            PaperDivider()

            if (data.customerId.isNotBlank()) PaperRow("ID Pelanggan", data.customerId)
            if (data.customerName.isNotBlank()) PaperRow("Nama", data.customerName)
            if (data.packageName.isNotBlank()) PaperRow("Paket", data.packageName)
            if (data.billingPeriod.isNotBlank() && data.billingPeriod != "-") {
                PaperRow(data.billingPeriodLabel, data.billingPeriod)
            }
            if (status == ReceiptStatus.MENUNGGU && data.paymentCode.isNotBlank()) {
                PaperDivider()
                PaperRow("Kode Bayar", data.paymentCode, boldValue = true)
                if (data.expiryText.isNotBlank()) PaperRow("Bayar Sebelum", data.expiryText)
            }

            PaperDivider()

            PaperRow("Biaya Paket", FormatUtil.formatRupiah(data.packageAmount))
            if (data.channelFeeKnown) {
                PaperRow(data.methodFeeLabel, FormatUtil.formatRupiah(data.channelFee))
            }
            PaperRow(
                "Total Tagihan Starlite",
                FormatUtil.formatRupiah(data.starliteTotal),
                boldLabel = true,
                boldValue = true
            )
            if (data.customAdminFee > 0) {
                PaperRow("Biaya Admin Toko", FormatUtil.formatRupiah(data.customAdminFee))
            }

            PaperDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "TOTAL DIBAYAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 6.dp)
                )
                Text(
                    text = FormatUtil.formatRupiah(data.grandTotal),
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    textAlign = TextAlign.End
                )
            }

            if (data.footerMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = data.footerMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PaperDivider() {
    // Garis putus tipis seperti struk kertas.
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .height(1.dp)
            .clearAndSetSemantics { }
    ) {
        drawLine(
            color = BorderColor,
            start = androidx.compose.ui.geometry.Offset(0f, 0f),
            end = androidx.compose.ui.geometry.Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f
            )
        )
    }
}

@Composable
private fun PaperRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    boldLabel: Boolean = false,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (boldLabel) FontWeight.Bold else FontWeight.Normal,
            color = if (boldLabel) TextPrimary else TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.4f)
        )
    }
}
