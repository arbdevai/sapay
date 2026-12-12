package com.arbdev.sapay.ui.components

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.util.PrinterAccess
import com.arbdev.sapay.ui.util.ThermalPrinterUtil

/**
 * Pilih printer thermal terpasang. Keadaan izin ditolak, Bluetooth mati, dan
 * belum pairing dibedakan dengan pesan serta jalan keluar masing-masing.
 */
@SuppressLint("MissingPermission")
@Composable
fun PrinterSelectionDialog(
    selectedMac: String?,
    paperWidthMm: Int = 58,
    confirmLabel: String = "Pakai Printer Ini",
    onDismiss: () -> Unit,
    onPrinterSelected: (BluetoothDevice) -> Unit
) {
    val context = LocalContext.current
    val permissionGate = rememberBluetoothPermissionGate()
    var access by remember { mutableStateOf<PrinterAccess>(ThermalPrinterUtil.printerAccess(context)) }
    var selectedDevice by remember { mutableStateOf<BluetoothDevice?>(null) }
    var permissionAsked by remember { mutableStateOf(false) }

    fun refresh() {
        access = ThermalPrinterUtil.printerAccess(context)
        val ready = access as? PrinterAccess.Ready
        if (ready != null && selectedDevice == null && selectedMac != null) {
            selectedDevice = ready.devices.firstOrNull {
                it.address.equals(selectedMac, ignoreCase = true)
            }
        }
    }

    fun requestPermission() {
        permissionAsked = true
        permissionGate.request(
            onGranted = { refresh() },
            onDenied = { access = PrinterAccess.PermissionDenied }
        )
    }

    LaunchedEffect(Unit) {
        refresh()
        if (access is PrinterAccess.PermissionDenied && !permissionAsked) {
            requestPermission()
        }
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
                            imageVector = Icons.Default.Print,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pilih Printer Bluetooth",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Printer thermal kertas ${paperWidthMm}mm",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { refresh() }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Muat ulang daftar printer",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                when (val state = access) {
                    is PrinterAccess.PermissionDenied -> {
                        PrinterStateCard(
                            icon = { tint ->
                                Icon(
                                    imageVector = Icons.Default.BluetoothDisabled,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(36.dp)
                                )
                            },
                            title = "Izin Bluetooth Belum Diberikan",
                            message = "SaPay butuh izin Bluetooth untuk terhubung ke printer. " +
                                "Tanpa izin ini daftar printer tidak bisa ditampilkan.",
                            primaryLabel = "Berikan Izin Bluetooth",
                            onPrimary = { requestPermission() },
                            secondaryLabel = "Buka Pengaturan Aplikasi",
                            onSecondary = { openAppSettings(context) }
                        )
                    }

                    is PrinterAccess.BluetoothOff -> {
                        PrinterStateCard(
                            icon = { tint ->
                                Icon(
                                    imageVector = Icons.Default.BluetoothDisabled,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(36.dp)
                                )
                            },
                            title = "Bluetooth Tidak Aktif",
                            message = "Aktifkan Bluetooth di HP, nyalakan printer, lalu muat ulang daftar ini.",
                            primaryLabel = "Buka Pengaturan Bluetooth",
                            onPrimary = { openBluetoothSettings(context) },
                            secondaryLabel = "Muat Ulang",
                            onSecondary = { refresh() }
                        )
                    }

                    is PrinterAccess.NoAdapter -> {
                        PrinterStateCard(
                            icon = { tint ->
                                Icon(
                                    imageVector = Icons.Default.BluetoothDisabled,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(36.dp)
                                )
                            },
                            title = "Bluetooth Tidak Tersedia",
                            message = "Perangkat ini tidak memiliki Bluetooth, jadi struk tidak bisa " +
                                "dicetak langsung. Struk tetap bisa dikirim lewat WhatsApp.",
                            primaryLabel = "Tutup",
                            onPrimary = onDismiss
                        )
                    }

                    is PrinterAccess.NoBondedDevices -> {
                        PrinterStateCard(
                            icon = { tint ->
                                Icon(
                                    imageVector = Icons.Default.Bluetooth,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(36.dp)
                                )
                            },
                            title = "Belum Ada Printer Terpasang",
                            message = "Pasangkan (pairing) printer thermal lewat Pengaturan Bluetooth " +
                                "Android terlebih dahulu, lalu kembali ke sini dan muat ulang.",
                            primaryLabel = "Pasangkan Printer",
                            onPrimary = { openBluetoothSettings(context) },
                            secondaryLabel = "Muat Ulang",
                            onSecondary = { refresh() }
                        )
                    }

                    is PrinterAccess.Ready -> {
                        Text(
                            text = "Printer terpasang",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 264.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.devices, key = { it.address }) { device ->
                                val isSelected = selectedDevice?.address == device.address ||
                                    (selectedDevice == null &&
                                        device.address.equals(selectedMac, ignoreCase = true))
                                val deviceName = device.name ?: "Printer Bluetooth"
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) PrimaryBlueLight else CardSurface,
                                    border = BorderStroke(
                                        if (isSelected) 1.5.dp else 1.dp,
                                        if (isSelected) PrimaryBlue else BorderColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .selectable(
                                            selected = isSelected,
                                            role = Role.RadioButton
                                        ) { selectedDevice = device }
                                        .semantics {
                                            contentDescription =
                                                "$deviceName, ${if (isSelected) "terpilih" else "belum terpilih"}"
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Print,
                                            contentDescription = null,
                                            tint = if (isSelected) PrimaryBlue else TextSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = deviceName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = TextPrimary
                                            )
                                            // Alamat MAC hanya penanda visual, tidak dibacakan TalkBack.
                                            Text(
                                                text = device.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                modifier = Modifier.clearAndSetSemantics { }
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = PrimaryBlue,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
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
                        onClick = { selectedDevice?.let(onPrinterSelected) },
                        enabled = selectedDevice != null,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrinterStateCard(
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BackgroundLight,
        border = BorderStroke(1.dp, BorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            icon(ErrorRed)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onPrimary,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (secondaryLabel != null && onSecondary != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSecondary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = secondaryLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue
                    )
                }
            }
        }
    }
}
