package com.arbdev.sapay.ui.components

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.arbdev.sapay.data.model.StoreConfig
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.util.ThermalPrinterUtil
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

private enum class TestPrintState { IDLE, PRINTING, SUCCESS, ERROR }

/**
 * Pengaturan Struk & Printer: identitas toko, logo, biaya admin default,
 * lebar kertas 58/80mm, printer default, dan tes cetak.
 */
@SuppressLint("MissingPermission")
@Composable
fun ReceiptSettingsDialog(
    initialConfig: StoreConfig,
    onDismiss: () -> Unit,
    onSave: (StoreConfig) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val permissionGate = rememberBluetoothPermissionGate()

    var storeName by remember { mutableStateOf(initialConfig.storeName) }
    var storeAddress by remember { mutableStateOf(initialConfig.storeAddress) }
    var storePhone by remember { mutableStateOf(initialConfig.storePhone) }
    var storeFooter by remember { mutableStateOf(initialConfig.storeFooter) }
    var adminFeeText by remember { mutableStateOf(initialConfig.customAdminFee.toInt().toString()) }
    var logoUriString by remember { mutableStateOf(initialConfig.storeLogoUri) }
    var paperWidthMm by remember { mutableIntStateOf(if (initialConfig.paperWidthMm >= 80) 80 else 58) }
    var printerMac by remember { mutableStateOf(initialConfig.printerMac) }
    var printerName by remember { mutableStateOf(initialConfig.printerName) }

    var showPrinterDialog by remember { mutableStateOf(false) }
    var testState by remember { mutableStateOf(TestPrintState.IDLE) }
    var testMessage by remember { mutableStateOf("") }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            copyUriToInternalStorage(context, uri)?.let { logoUriString = it }
        }
    }

    fun currentConfig(): StoreConfig = initialConfig.copy(
        storeName = storeName.ifBlank { "SaPay Outlet" },
        storeAddress = storeAddress,
        storePhone = storePhone,
        storeFooter = storeFooter.ifBlank { "Terima kasih atas pembayaran Anda." },
        customAdminFee = adminFeeText.toDoubleOrNull() ?: 0.0,
        storeLogoUri = logoUriString,
        printerMac = printerMac,
        printerName = printerName,
        paperWidthMm = paperWidthMm
    )

    fun runTestPrint(device: BluetoothDevice) {
        if (testState == TestPrintState.PRINTING) return
        testState = TestPrintState.PRINTING
        testMessage = ""
        coroutineScope.launch {
            val result = ThermalPrinterUtil.printTestPage(context, device, currentConfig())
            if (result.isSuccess) {
                testState = TestPrintState.SUCCESS
                testMessage = "Data tes terkirim ke printer. Periksa kertas: teks harus " +
                    "terbaca penuh sampai tepi kanan."
            } else {
                testState = TestPrintState.ERROR
                testMessage = result.exceptionOrNull()?.message
                    ?: "Gagal mencetak. Pastikan printer menyala dan dekat dengan HP."
            }
        }
    }

    fun onTestPrintClick() {
        permissionGate.request(
            onGranted = {
                val device = ThermalPrinterUtil.findBondedPrinter(context, printerMac)
                if (device == null) {
                    testState = TestPrintState.ERROR
                    testMessage = if (printerMac.isNullOrBlank()) {
                        "Pilih printer default dulu, lalu tes cetak."
                    } else {
                        "Printer tersimpan tidak ditemukan. Pastikan printer menyala, " +
                            "sudah terpasang (pairing), lalu pilih ulang printer."
                    }
                    showPrinterDialog = true
                } else {
                    runTestPrint(device)
                }
            },
            onDenied = {
                testState = TestPrintState.ERROR
                testMessage = "Izin Bluetooth belum diberikan. Berikan izin Bluetooth " +
                    "untuk SaPay di pengaturan aplikasi, lalu coba lagi."
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PrimaryBlueLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Store,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Struk & Printer",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Identitas toko, kertas, dan printer default",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsLabel("Logo toko")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BackgroundLight)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val logoBitmap = remember(logoUriString) {
                        logoUriString?.let { path ->
                            try {
                                val file = File(path)
                                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                    if (logoBitmap != null) {
                        Image(
                            bitmap = logoBitmap.asImageBitmap(),
                            contentDescription = "Logo toko",
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BorderColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (logoUriString != null) "Logo terpasang" else "Belum ada logo",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Muncul di struk cetak dan gambar WA",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Pilih logo toko",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (logoUriString != null) {
                        IconButton(
                            onClick = { logoUriString = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus logo toko",
                                tint = ErrorRed,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = "Nama toko / konter"
                )
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(
                    value = storeAddress,
                    onValueChange = { storeAddress = it },
                    label = "Alamat / lokasi toko"
                )
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(
                    value = storePhone,
                    onValueChange = { storePhone = it },
                    label = "Nomor HP / WhatsApp toko",
                    keyboardType = KeyboardType.Phone
                )
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(
                    value = adminFeeText,
                    onValueChange = { adminFeeText = it.filter { ch -> ch.isDigit() } },
                    label = "Biaya admin toko default (Rp)",
                    keyboardType = KeyboardType.Number,
                    prefix = "Rp "
                )
                Text(
                    text = "Biaya admin toko ditambahkan di struk, di luar tagihan Starlite. Isi 0 bila tidak dipakai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                SettingsTextField(
                    value = storeFooter,
                    onValueChange = { storeFooter = it },
                    label = "Catatan / footer struk",
                    singleLine = false
                )

                Spacer(modifier = Modifier.height(16.dp))
                SettingsLabel("Lebar kertas printer")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(58, 80).forEach { width ->
                        val selected = paperWidthMm == width
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) PrimaryBlueLight else CardSurface,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) PrimaryBlue else BorderColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .selectable(selected = selected, role = Role.RadioButton) {
                                    paperWidthMm = width
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${width}mm",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (width == 58) "32 kolom" else "48 kolom",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                SettingsLabel("Printer default")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BackgroundLight)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = printerName?.takeIf { it.isNotBlank() }
                                ?: if (printerMac.isNullOrBlank()) "Belum dipilih" else "Printer tersimpan",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Cetak struk langsung ke printer ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { showPrinterDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(
                            text = if (printerMac.isNullOrBlank()) "Pilih" else "Ganti",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { onTestPrintClick() },
                    enabled = testState != TestPrintState.PRINTING,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    if (testState == TestPrintState.PRINTING) {
                        CircularProgressIndicator(
                            color = PrimaryBlue,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mengirim ke printer...",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryBlue
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tes Cetak",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryBlue
                        )
                    }
                }

                if (testState == TestPrintState.SUCCESS || testState == TestPrintState.ERROR) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val success = testState == TestPrintState.SUCCESS
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (success) SuccessGreenLight else ErrorRedLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (success) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = testMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (success) SuccessGreen else ErrorRed
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.height(50.dp)) {
                        Text(
                            text = "Batal",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(currentConfig()) },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(
                            text = "Simpan Pengaturan",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showPrinterDialog) {
        PrinterSelectionDialog(
            selectedMac = printerMac,
            paperWidthMm = paperWidthMm,
            confirmLabel = "Jadikan Printer Default",
            onDismiss = { showPrinterDialog = false },
            onPrinterSelected = { device ->
                printerMac = device.address
                printerName = device.name
                showPrinterDialog = false
                testState = TestPrintState.IDLE
                testMessage = ""
            }
        )
    }
}

@Composable
private fun SettingsLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        prefix = prefix?.let { { Text(it, style = MaterialTheme.typography.bodyMedium) } },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 2,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryBlue,
            unfocusedBorderColor = BorderColor,
            focusedContainerColor = CardSurface,
            unfocusedContainerColor = CardSurface
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun copyUriToInternalStorage(context: Context, uri: Uri): String? {
    return try {
        val destFile = File(context.filesDir, "store_logo.png")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
        destFile.absolutePath
    } catch (_: Exception) {
        null
    }
}
