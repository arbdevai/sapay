package com.arbdev.sapay.ui.screens

import com.arbdev.sapay.ui.util.FormatUtil

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arbdev.sapay.BuildConfig
import com.arbdev.sapay.data.model.BillHistoryItem
import com.arbdev.sapay.data.model.PaymentChannelGroup
import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.data.model.StoreConfig
import com.arbdev.sapay.data.model.UserProfile
import com.arbdev.sapay.ui.components.NotificationType
import com.arbdev.sapay.ui.components.ReceiptPreviewModal
import com.arbdev.sapay.ui.components.ReceiptSettingsDialog
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.viewmodel.AuthUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    state: AuthUiState,
    onPhoneChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onRequestLogout: () -> Unit,
    onDismissLogout: () -> Unit,
    onRequestForgotPassword: () -> Unit,
    onDismissForgotPassword: () -> Unit,
    onSendResetPassword: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreHistory: () -> Unit = {},
    onPayFromHistory: (BillHistoryItem) -> Unit,
    onRenewPackageClick: (UserProfile) -> Unit,
    onCheckUpdateClick: () -> Unit,
    storeConfig: StoreConfig = StoreConfig(),
    onSaveStoreConfig: (StoreConfig) -> Unit = {},
    onShowNotification: (String, NotificationType) -> Unit = { _, _ -> },
    hasNotificationPermission: Boolean = false,
    onRequestNotificationPermission: () -> Unit = {},
    paymentChannels: List<PaymentChannelGroup> = emptyList(),
    onLoadPaymentChannels: () -> Unit = {}
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var resetPhoneInput by remember(state.phoneInput) { mutableStateOf(state.phoneInput) }
    var selectedReceiptItem by remember { mutableStateOf<BillHistoryItem?>(null) }
    var showReceiptSettings by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (state.isLoggedIn) PrimaryBlueLight else PrimaryBlue.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isLoggedIn) Icons.Default.Person else Icons.Default.Lock,
                            contentDescription = null,
                            tint = PrimaryBlue
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (state.isLoggedIn) "Akun Starlite" else "Login Akun",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (state.isLoggedIn) {
                                FormatUtil.prettyName(state.profile?.name).ifBlank { "Detail layanan & invoice" }
                            } else {
                                "Masuk untuk cek paket & riwayat tagihan"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                }

                if (state.isLoggedIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Muat Ulang",
                                tint = PrimaryBlue
                            )
                        }
                    }
                }
            }
        }

        if (!state.isLoggedIn) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PrimaryBlueLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Wifi,
                                    contentDescription = null,
                                    tint = PrimaryBlue
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Login Starlite",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Gunakan nomor HP & password akun Anda",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        OutlinedTextField(
                            value = state.phoneInput,
                            onValueChange = { input ->
                                onPhoneChanged(input.filter { it.isDigit() })
                            },
                            label = { Text("Nomor Handphone") },
                            placeholder = { Text("08123456789") },
                            leadingIcon = {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = PrimaryBlue)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = state.passwordInput,
                            onValueChange = onPasswordChanged,
                            label = { Text("Password") },
                            placeholder = { Text("Masukkan password akun") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = PrimaryBlue)
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onRequestForgotPassword,
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Lupa Password?",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                            }
                        }

                        if (!state.errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = ErrorRedLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onLoginClick,
                            enabled = !state.isLoading,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text("Masuk ke Akun", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = PrimaryBlueLight.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Belum punya akun Starlite? Silakan mendaftar sebagai pelanggan di starliteindonesia.com",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrimaryBlueDark,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Logged in: Profile Card (Persis seperti web Starlite)
            val profile = state.profile
            if (profile != null) {
                item {
                    UserProfileDetailsCard(
                        profile = profile,
                        onRenewPackage = { onRenewPackageClick(profile) },
                        onLogout = onRequestLogout
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            } else if (state.isLoadingProfile) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PrimaryBlue)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            } else {
                // Profile null and not loading (e.g. error loading profile)
                item {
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
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Gagal Memuat Profil Akun",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.errorMessage ?: "Terjadi kesalahan saat memuat data profil akun Anda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRequestLogout,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Keluar Akun")
                                }
                                Button(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Coba Lagi")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }

            // History Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Riwayat Pembayaran & Tagihan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    if (state.isLoadingHistory) {
                        CircularProgressIndicator(
                            color = PrimaryBlue,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (state.history.isEmpty() && !state.isLoadingHistory) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada data riwayat transaksi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(state.history) { item ->
                    WebHistoryItemCard(
                        item = item,
                        onPayClick = { onPayFromHistory(item) },
                        onPrintReceiptClick = { selectedReceiptItem = item }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (state.hasMoreHistory) {
                    item {
                        OutlinedButton(
                            onClick = onLoadMoreHistory,
                            enabled = !state.isLoadingHistory,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = if (state.isLoadingHistory) "Memuat..." else "Muat Riwayat Lainnya",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))

            // Pengaturan Struk & Printer (toko, tidak butuh login)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(PrimaryBlueLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Struk & Printer",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = buildString {
                                    append(storeConfig.storeName)
                                    append(" · kertas ")
                                    append(if (storeConfig.paperWidthMm >= 80) "80mm" else "58mm")
                                    append(" · ")
                                    append(
                                        storeConfig.printerName?.takeIf { it.isNotBlank() }
                                            ?: "printer belum dipilih"
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showReceiptSettings = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Atur Struk & Printer",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryBlue
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))

            // Notification Permission & Status Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (hasNotificationPermission) SuccessGreenLight else Color(0xFFFEF3C7)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasNotificationPermission) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = if (hasNotificationPermission) SuccessGreen else Color(0xFFD97706),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Notifikasi Pengingat Tagihan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (hasNotificationPermission) "Aktif di Status Bar" else "Belum Diaktifkan",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasNotificationPermission) SuccessGreen else Color(0xFFD97706),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pengingat jatuh tempo otomatis di status bar HP saat ada tagihan WiFi Starlite yang belum dibayar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    if (!hasNotificationPermission) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRequestNotificationPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Aktifkan Izin Notifikasi", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))

            // App Version & In-App Updater Section
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Tentang SaPay",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Aplikasi Resmi Pelanggan WiFi Starlite • v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = onCheckUpdateClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Periksa Pembaruan Aplikasi")
                    }
                }
            }
        }
    }

    if (state.showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissLogout,
            icon = {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Keluar dari Akun?",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin keluar dari akun Starlite? Anda harus memasukkan nomor HP dan password kembali untuk melihat invoice dan profil Anda.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = onLogoutClick,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Ya, Keluar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissLogout,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (state.showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = onDismissForgotPassword,
            icon = {
                Icon(
                    imageVector = Icons.Default.LockReset,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Lupa Password Akun",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = "Masukkan nomor handphone akun Starlite Anda. Sistem akan mengirim link reset password resmi via WhatsApp:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = resetPhoneInput,
                        onValueChange = { resetPhoneInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Nomor Handphone") },
                        placeholder = { Text("08123456789") },
                        leadingIcon = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = PrimaryBlue)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSendResetPassword(resetPhoneInput) },
                    enabled = !state.isResettingPassword && resetPhoneInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (state.isResettingPassword) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Kirim Link WA", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissForgotPassword,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (showReceiptSettings) {
        ReceiptSettingsDialog(
            initialConfig = storeConfig,
            onDismiss = { showReceiptSettings = false },
            onSave = { newConfig ->
                showReceiptSettings = false
                onSaveStoreConfig(newConfig)
                onShowNotification("Pengaturan struk disimpan", NotificationType.SUCCESS)
            }
        )
    }

    if (selectedReceiptItem != null) {
        val item = selectedReceiptItem!!
        val packageName = item.regionalPackage?.packageInfo?.name ?: item.regionalPackage?.name ?: ""
        // Tanggal/metode dari transaksi yang benar-benar settle, bukan transaksi pertama.
        val settledTx = item.transactionList.firstOrNull {
            it.paymentStatus.equals("settle", ignoreCase = true) ||
                it.paymentStatus.equals("success", ignoreCase = true) ||
                it.paymentStatus.equals("paid", ignoreCase = true)
        }
        val settlementDate = formatIndonesianDate(settledTx?.settlementDate, withTime = true)
        val dueDate = formatIndonesianDate(item.dueDate, withTime = false)
        val customerId = state.profile?.customerId ?: state.phoneInput
        val customerName = state.profile?.name ?: ""
        // Fee metode struk riwayat: barisnya wajib tampil. Nominal diambil
        // berurutan dari selisih total riwayat terhadap harga paket, lalu
        // rumus fee channel yang cocok dengan metode transaksi settle.
        LaunchedEffect(item.id, item.code) { onLoadPaymentChannels() }
        val invoiceAmount = item.amount ?: 0.0
        val packagePrice = item.regionalPackage?.price ?: 0.0
        val methodLabel = settledTx?.methodLabel ?: ""
        fun normalize(text: String) = text.lowercase().filter { it.isLetterOrDigit() }
        val normalizedMethod = normalize(methodLabel)
        val matchedChannel = if (normalizedMethod.isBlank()) null else {
            paymentChannels.flatMap { group ->
                group.paymentChannels.map { channel -> group to channel }
            }.firstOrNull { (group, channel) ->
                val candidates = listOfNotNull(channel.name, channel.codeBank, group.name)
                    .map { normalize(it) }.filter { it.isNotBlank() }
                candidates.any { candidate ->
                    candidate == normalizedMethod ||
                        normalizedMethod.contains(candidate) ||
                        candidate.contains(normalizedMethod)
                }
            }?.second
        }
        val baseForFee = when {
            packagePrice > 0.0 -> packagePrice
            invoiceAmount > 0.0 -> invoiceAmount
            else -> 0.0
        }
        val feeFromChannel = matchedChannel?.let { channelFeeAmount(it, baseForFee) } ?: 0.0
        val packageAmount: Double
        val channelFee: Double
        when {
            invoiceAmount > 0.0 && packagePrice > 0.0 && invoiceAmount > packagePrice -> {
                // Nominal riwayat sudah termasuk fee metode.
                packageAmount = packagePrice
                channelFee = invoiceAmount - packagePrice
            }
            feeFromChannel > 0.0 -> {
                // Nominal riwayat adalah harga paket; fee metode ditambahkan
                // agar total Starlite sama dengan yang dibayar pelanggan.
                packageAmount = baseForFee
                channelFee = feeFromChannel
            }
            else -> {
                packageAmount = if (invoiceAmount > 0.0) invoiceAmount else packagePrice
                channelFee = 0.0
            }
        }
        val amount = packageAmount + channelFee

        ReceiptPreviewModal(
            receiptData = ReceiptData(
                storeName = storeConfig.storeName,
                storeAddress = storeConfig.storeAddress,
                storePhone = storeConfig.storePhone,
                storeLogoPath = storeConfig.storeLogoUri,
                trxCode = settledTx?.trxCode?.takeIf { it.isNotBlank() } ?: item.code ?: "",
                paymentDate = if (settlementDate != "-") settlementDate else "",
                customerId = customerId,
                customerName = customerName,
                packageName = packageName,
                billingPeriod = if (dueDate != "-") dueDate else "",
                billingPeriodLabel = "Jatuh Tempo",
                packageAmount = packageAmount,
                channelFee = channelFee,
                channelFeeKnown = true,
                customAdminFee = storeConfig.customAdminFee,
                totalAmount = amount + storeConfig.customAdminFee,
                paymentMethod = methodLabel,
                status = "LUNAS",
                footerMessage = storeConfig.storeFooter
            ),
            storeConfig = storeConfig,
            onDismiss = { selectedReceiptItem = null },
            onSaveStoreConfig = onSaveStoreConfig,
            onShowNotification = onShowNotification
        )
    }
}

@Composable
fun UserProfileDetailsCard(
    profile: UserProfile,
    onRenewPackage: () -> Unit,
    onLogout: () -> Unit
) {
    val activePkg = profile.activeRegionalPackage

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Customer Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = FormatUtil.prettyName(profile.name).ifBlank { "Pelanggan Starlite" },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "ID: ${profile.customerId ?: "-"}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }

                val status = profile.status ?: "active"
                val (badgeColor, badgeBg, statusLabel) = when (status.lowercase()) {
                    "active" -> Triple(SuccessGreen, SuccessGreenLight, "Aktif")
                    "nearly-expired" -> Triple(WarningYellow, AccentOrangeLight, "Segera Berakhir")
                    "dismantle", "isolated" -> Triple(ErrorRed, ErrorRedLight, "Nonaktif")
                    else -> Triple(PrimaryBlue, PrimaryBlueLight, status)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Contact info
            DetailItem(label = "Nomor Telepon", value = profile.phoneNumber ?: "-")
            if (!profile.email.isNullOrBlank()) {
                DetailItem(label = "Email", value = profile.email)
            }
            if (!profile.address.isNullOrBlank()) {
                DetailItem(label = "Alamat", value = profile.address, stacked = true)
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = BorderColor)
            Spacer(modifier = Modifier.height(16.dp))

            // Active Package Card
            Text(
                text = "Paket Internet Aktif",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = activePkg?.name ?: activePkg?.packageInfo?.name ?: "Paket Reguler",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    if (!activePkg?.speedUpTo.isNullOrBlank()) {
                        Text(
                            text = "Kecepatan: ${activePkg?.speedUpTo}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                if (activePkg?.price != null && activePkg.price > 0) {
                    val formatted = FormatUtil.formatRupiah(activePkg.price)
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Expiry Date & Remaining Days (Persis seperti di web Starlite)
            val expireDateStr = profile.activePackageExpireDate
            var daysRemaining = "-"
            var daysLeft: Long? = null
            val formattedDueDate = formatIndonesianDate(expireDateStr, withTime = false)

            if (!expireDateStr.isNullOrBlank()) {
                try {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val expireDate = sdf.parse(expireDateStr.substring(0, 10))
                    if (expireDate != null) {
                        val diff = expireDate.time - System.currentTimeMillis()
                        val days = TimeUnit.DAYS.convert(diff, TimeUnit.MILLISECONDS) + 1
                        daysLeft = days
                        daysRemaining = if (days >= 0) "$days Hari" else "Lewat Jatuh Tempo"
                    }
                } catch (_: Exception) {}
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if ((daysLeft ?: 99L) <= 7L) AccentOrangeLight else PrimaryBlueLight)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Jatuh Tempo", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(text = formattedDueDate, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if ((daysLeft ?: 99L) <= 7L) OnAccentOrangeLight else PrimaryBlueDark)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Sisa Hari", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(text = daysRemaining, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (daysRemaining.contains("Lewat")) ErrorRed else if ((daysLeft ?: 99L) <= 7L) OnAccentOrangeLight else PrimaryBlueDark)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Button "Perpanjang / Bayar Paket"
            Button(
                onClick = onRenewPackage,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Payment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Perpanjang Paket / Bayar Tagihan", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = onLogout,
                colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Keluar dari Akun Starlite", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun WebHistoryItemCard(
    item: BillHistoryItem,
    onPayClick: () -> Unit,
    onPrintReceiptClick: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val isPaid = item.isPaid == true

            // Date & Status calculation
            val formattedDueDate = formatIndonesianDate(item.dueDate, withTime = false)
            var isLate = false

            if (!item.dueDate.isNullOrBlank()) {
                try {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val date = sdf.parse(item.dueDate.substring(0, 10))
                    if (date != null) {
                        isLate = Date().after(date)
                    }
                } catch (_: Exception) {}
            }

            // Settlement date if paid (formatted with Indonesian full month name e.g. 11 Oktober 2026, 14:30 WIB)
            val settlementRaw = item.transactionList.firstOrNull {
            it.paymentStatus.equals("settle", ignoreCase = true) ||
                it.paymentStatus.equals("success", ignoreCase = true) ||
                it.paymentStatus.equals("paid", ignoreCase = true)
        }?.settlementDate
            val formattedSettlement = formatIndonesianDate(settlementRaw, withTime = true)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                val packageName = item.regionalPackage?.packageInfo?.name
                    ?: item.regionalPackage?.name
                    ?: "Langganan WiFi"

                Text(
                    text = packageName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlueDark
                )

                val (badgeBg, badgeColor, statusText) = when {
                    isPaid -> Triple(SuccessGreenLight, SuccessGreen, "Tagihan Lunas")
                    isLate -> Triple(ErrorRedLight, ErrorRed, "Lewat Jatuh Tempo")
                    else -> Triple(AccentOrangeLight, AccentOrange, "Belum Dibayar")
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val amount = item.amount ?: item.regionalPackage?.price ?: 0.0
            val formatted = FormatUtil.formatRupiah(amount)
            Text(
                text = "$formatted / bulan",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (isPaid && !settlementRaw.isNullOrBlank()) {
                Text(
                    text = "Lunas dibayarkan pada $formattedSettlement",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = SuccessGreen
                )
            } else {
                Text(
                    text = "Jatuh tempo: $formattedDueDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLate) ErrorRed else TextSecondary
                )
            }

            if (!item.code.isNullOrBlank()) {
                Text(
                    text = "Kode Invoice: ${item.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (!isPaid) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onPayClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Bayar Sekarang", fontWeight = FontWeight.Bold)
                }
            } else if (onPrintReceiptClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onPrintReceiptClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cetak Nota / Struk Toko",
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryBlue
                    )
                }
            }
        }
    }
}

/**
 * Format string tanggal (ISO-8601, Timestamp, atau YYYY-MM-DD)
 * menjadi format bahasa Indonesia resmi dengan nama bulan lengkap
 * Contoh: "11 Oktober 2026, 15:45 WIB" atau "11 Oktober 2026"
 */
fun formatIndonesianDate(rawDateStr: String?, withTime: Boolean = true): String {
    if (rawDateStr.isNullOrBlank()) return "-"
    val formats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") },
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") },
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    )

    for (sdf in formats) {
        try {
            val date = sdf.parse(rawDateStr)
            if (date != null) {
                val hasTime = rawDateStr.contains("T") || rawDateStr.contains(":")
                val pattern = if (withTime && hasTime) {
                    "dd MMMM yyyy, HH:mm 'WIB'"
                } else {
                    "dd MMMM yyyy"
                }
                val outputFormat = SimpleDateFormat(pattern, Locale("id", "ID")).apply {
                    if (hasTime) {
                        timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
                    }
                }
                return outputFormat.format(date)
            }
        } catch (_: Exception) {}
    }

    // Fallback: jika dimulai dengan YYYY-MM-DD
    return try {
        if (rawDateStr.length >= 10 && rawDateStr[4] == '-' && rawDateStr[7] == '-') {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(rawDateStr.substring(0, 10))
            if (date != null) {
                SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(date)
            } else rawDateStr
        } else rawDateStr
    } catch (_: Exception) {
        rawDateStr
    }
}
