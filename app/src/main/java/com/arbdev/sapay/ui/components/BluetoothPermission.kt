package com.arbdev.sapay.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.arbdev.sapay.ui.util.ThermalPrinterUtil

/**
 * Penjaga izin BLUETOOTH_CONNECT (Android 12+). Panggil [request] sebelum
 * akses Bluetooth apa pun; [onGranted] jalan bila izin sudah ada atau baru
 * diberikan, [onDenied] bila pengguna menolak.
 */
class BluetoothPermissionGate internal constructor(
    private val context: Context,
    private val launch: () -> Unit,
    private val setCallbacks: (onGranted: () -> Unit, onDenied: () -> Unit) -> Unit
) {
    val hasPermission: Boolean
        get() = ThermalPrinterUtil.hasBluetoothPermission(context)

    fun request(onGranted: () -> Unit, onDenied: () -> Unit) {
        if (hasPermission || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onGranted()
        } else {
            setCallbacks(onGranted, onDenied)
            launch()
        }
    }
}

@Composable
fun rememberBluetoothPermissionGate(): BluetoothPermissionGate {
    val context = LocalContext.current
    var onGranted by remember { mutableStateOf<() -> Unit>({}) }
    var onDenied by remember { mutableStateOf<() -> Unit>({}) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onGranted() else onDenied()
    }
    return remember(context) {
        BluetoothPermissionGate(
            context = context,
            launch = { launcher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
            setCallbacks = { granted, denied ->
                onGranted = granted
                onDenied = denied
            }
        )
    }
}

/** Jalan keluar bila izin ditolak permanen: pengaturan aplikasi di Android. */
fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

fun openBluetoothSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
