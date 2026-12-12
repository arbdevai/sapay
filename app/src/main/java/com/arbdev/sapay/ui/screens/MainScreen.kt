package com.arbdev.sapay.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arbdev.sapay.ui.components.InAppNotificationBanner
import com.arbdev.sapay.ui.components.InAppNotificationData
import com.arbdev.sapay.ui.components.NotificationPermissionDialog
import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.ui.components.NotificationType
import com.arbdev.sapay.ui.components.ReceiptPreviewModal
import com.arbdev.sapay.ui.util.StatusBarNotificationUtil
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.viewmodel.AuthViewModel
import com.arbdev.sapay.ui.viewmodel.BillingViewModel
import com.arbdev.sapay.ui.viewmodel.UpdateViewModel

enum class MainTab {
    BILLING, TRANSACTION, ACCOUNT
}

enum class BillingSubScreen {
    DASHBOARD, CHANNELS, DETAIL
}

@Composable
fun MainScreen(
    billingViewModel: BillingViewModel,
    authViewModel: AuthViewModel,
    updateViewModel: UpdateViewModel
) {
    val context = LocalContext.current
    val billingState by billingViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()
    val updateState by updateViewModel.uiState.collectAsState()

    var selectedTab by remember { mutableStateOf(MainTab.BILLING) }
    var currentSubScreen by remember { mutableStateOf(BillingSubScreen.DASHBOARD) }

    var currentNotification by remember { mutableStateOf<InAppNotificationData?>(null) }
    var showTransactionReceipt by remember { mutableStateOf(false) }

    // Back dari detail: pembayaran pending tersimpan di tab Transaksi
    BackHandler(enabled = currentSubScreen != BillingSubScreen.DASHBOARD) {
        if (currentSubScreen == BillingSubScreen.DETAIL && billingState.hasPendingPayment) {
            currentNotification = InAppNotificationData(
                message = "Pembayaran tersimpan di tab Transaksi. Anda bisa melanjutkannya kapan saja.",
                type = NotificationType.INFO
            )
            currentSubScreen = BillingSubScreen.DASHBOARD
            selectedTab = MainTab.TRANSACTION
        } else {
            currentSubScreen = BillingSubScreen.DASHBOARD
        }
    }

    var hasNotificationPermission by remember {
        mutableStateOf(StatusBarNotificationUtil.hasNotificationPermission(context))
    }
    var showPermissionDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        if (isGranted) {
            currentNotification = InAppNotificationData(
                message = "Izin notifikasi status bar berhasil diaktifkan!",
                type = NotificationType.SUCCESS
            )
        }
    }

    // Munculkan dialog izin saat pertama kali di-install / jika izin belum diaktifkan
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            showPermissionDialog = true
        }
    }

    // Always automatically check for update & reload fresh banners on app resume
    LifecycleResumeEffect(Unit) {
        updateViewModel.checkForUpdate(manual = false)
        billingViewModel.loadBanners()
        billingViewModel.refreshTransaction()
        hasNotificationPermission = StatusBarNotificationUtil.hasNotificationPermission(context)
        onPauseOrDispose { }
    }

    // Notifikasi status bar pengingat tagihan untuk akun pengguna yang sudah terdaftar / login
    LaunchedEffect(authState.history, authState.profile, hasNotificationPermission) {
        if (hasNotificationPermission) {
            val unpaidBill = authState.history.firstOrNull { it.isPaid == false }
            if (unpaidBill != null) {
                val customerName = authState.profile?.name ?: "Pelanggan Starlite"
                val customerId = authState.profile?.customerId ?: authState.phoneInput
                val packageName = unpaidBill.regionalPackage?.packageInfo?.name ?: unpaidBill.regionalPackage?.name ?: "Paket Internet WiFi"
                val amount = unpaidBill.amount ?: unpaidBill.regionalPackage?.price ?: 0.0
                val dueDate = formatIndonesianDate(unpaidBill.dueDate, withTime = false)

                StatusBarNotificationUtil.showBillDueNotification(
                    context = context,
                    customerName = customerName,
                    customerId = customerId,
                    amount = amount,
                    dueDate = dueDate,
                    packageName = packageName
                )
            }
        }
    }

    // Notifikasi status bar saat ada transaksi menunggu pembayaran (QRIS / VA)
    LaunchedEffect(billingState.currentPayment, billingState.isPaymentSuccess, hasNotificationPermission) {
        val p = billingState.currentPayment
        if (hasNotificationPermission && p != null && billingState.hasPendingPayment) {
            StatusBarNotificationUtil.showPendingPaymentNotification(
                context = context,
                customerName = billingState.customerInfo?.name ?: "Pelanggan Starlite",
                trxCode = p.trxCode ?: "-",
                amount = p.grandTotal ?: 0.0,
                paymentMethod = p.paymentMethod ?: "Online"
            )
        }
    }

    // Hapus notifikasi status bar jika tagihan sudah berhasil dibayar / lunas
    LaunchedEffect(billingState.isPaymentSuccess) {
        if (billingState.isPaymentSuccess) {
            StatusBarNotificationUtil.clearBillNotification(context)
        }
    }

    LaunchedEffect(updateState.infoMessage) {
        val msg = updateState.infoMessage
        if (!msg.isNullOrBlank()) {
            val type = if (msg.contains("gagal", ignoreCase = true) || msg.contains("error", ignoreCase = true)) {
                NotificationType.ERROR
            } else if (msg.contains("terbaru", ignoreCase = true) || msg.contains("berhasil", ignoreCase = true)) {
                NotificationType.SUCCESS
            } else {
                NotificationType.INFO
            }
            currentNotification = InAppNotificationData(message = msg, type = type)
            updateViewModel.clearInfoMessage()
        }
    }

    LaunchedEffect(billingState.statusMessage) {
        val msg = billingState.statusMessage
        if (!msg.isNullOrBlank()) {
            val type = if (msg.contains("berhasil", ignoreCase = true) || msg.contains("lunas", ignoreCase = true)) {
                NotificationType.SUCCESS
            } else if (msg.contains("gagal", ignoreCase = true) || msg.contains("kesalahan", ignoreCase = true) ||
                msg.contains("pemeliharaan", ignoreCase = true) || msg.contains("maintenance", ignoreCase = true)) {
                NotificationType.ERROR
            } else {
                NotificationType.INFO
            }
            currentNotification = InAppNotificationData(message = msg, type = type)
        }
    }

    LaunchedEffect(authState.statusMessage) {
        val msg = authState.statusMessage
        if (!msg.isNullOrBlank()) {
            val type = if (msg.contains("berhasil", ignoreCase = true) || msg.contains("sukses", ignoreCase = true)) {
                NotificationType.SUCCESS
            } else if (msg.contains("gagal", ignoreCase = true) || msg.contains("salah", ignoreCase = true) ||
                msg.contains("tidak cocok", ignoreCase = true)) {
                NotificationType.ERROR
            } else {
                NotificationType.INFO
            }
            currentNotification = InAppNotificationData(message = msg, type = type)
            authViewModel.clearStatusMessage()
        }
    }

    Scaffold(
        containerColor = BackgroundLight
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val showNavBar = currentSubScreen == BillingSubScreen.DASHBOARD || selectedTab != MainTab.BILLING

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (showNavBar) 84.dp else 0.dp)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (targetState.ordinal > initialState.ordinal) {
                            (slideInHorizontally(animationSpec = tween(280)) { width -> width / 5 } + fadeIn(animationSpec = tween(240)))
                                .togetherWith(slideOutHorizontally(animationSpec = tween(240)) { width -> -width / 5 } + fadeOut(animationSpec = tween(200)))
                        } else {
                            (slideInHorizontally(animationSpec = tween(280)) { width -> -width / 5 } + fadeIn(animationSpec = tween(240)))
                                .togetherWith(slideOutHorizontally(animationSpec = tween(240)) { width -> width / 5 } + fadeOut(animationSpec = tween(200)))
                        }
                    },
                    label = "mainTabTransition"
                ) { tab ->
                    when (tab) {
                        MainTab.BILLING -> {
                            AnimatedContent(
                                targetState = currentSubScreen,
                                transitionSpec = {
                                    val targetOrder = when (targetState) {
                                        BillingSubScreen.DASHBOARD -> 0
                                        BillingSubScreen.CHANNELS -> 1
                                        BillingSubScreen.DETAIL -> 2
                                    }
                                    val initialOrder = when (initialState) {
                                        BillingSubScreen.DASHBOARD -> 0
                                        BillingSubScreen.CHANNELS -> 1
                                        BillingSubScreen.DETAIL -> 2
                                    }
                                    if (targetOrder > initialOrder) {
                                        (slideInHorizontally(animationSpec = tween(300)) { width -> width / 3 } + fadeIn(animationSpec = tween(240)))
                                            .togetherWith(slideOutHorizontally(animationSpec = tween(260)) { width -> -width / 3 } + fadeOut(animationSpec = tween(200)))
                                    } else {
                                        (slideInHorizontally(animationSpec = tween(300)) { width -> -width / 3 } + fadeIn(animationSpec = tween(240)))
                                            .togetherWith(slideOutHorizontally(animationSpec = tween(260)) { width -> width / 3 } + fadeOut(animationSpec = tween(200)))
                                    }
                                },
                                label = "subScreenTransition"
                            ) { subScreen ->
                                when (subScreen) {
                                    BillingSubScreen.DASHBOARD -> {
                                        QuickBillScreen(
                                            state = billingState,
                                            updateAvailable = updateState.updateAvailable,
                                            latestReleaseTag = updateState.latestRelease?.tagName,
                                            onUpdateClick = { updateViewModel.showChangelog(true) },
                                            onQueryChanged = billingViewModel::onQueryChanged,
                                            onCheckBill = { billingViewModel.checkBill() },
                                            onConfirmCheckboxChanged = billingViewModel::onConfirmCheckboxChanged,
                                            onSelectPackage = billingViewModel::onSelectPackage,
                                            onProceedToPayment = {
                                                billingViewModel.loadPaymentChannels()
                                                currentSubScreen = BillingSubScreen.CHANNELS
                                            },
                                            onViewCurrentPayment = {
                                                billingViewModel.refreshTransaction()
                                                currentSubScreen = BillingSubScreen.DETAIL
                                            },
                                            onReactivateClick = { billingViewModel.reactivateCustomer() },
                                            onDismissReactivation = { billingViewModel.dismissReactivation() },
                                            onNavigateToAccount = {
                                                selectedTab = MainTab.ACCOUNT
                                                if (authState.isLoggedIn && authState.profile == null) {
                                                    authViewModel.loadProfileAndHistory()
                                                }
                                            },
                                            isLoggedIn = authState.isLoggedIn
                                        )
                                    }
                                    BillingSubScreen.CHANNELS -> {
                                        PaymentChannelScreen(
                                            state = billingState,
                                            onBackClick = { currentSubScreen = BillingSubScreen.DASHBOARD },
                                            onSelectChannel = billingViewModel::selectChannel,
                                            onConfirmPayment = {
                                                billingViewModel.processPayment(
                                                    onReadyToPay = {
                                                        currentSubScreen = BillingSubScreen.DETAIL
                                                    }
                                                )
                                            },
                                            onRetry = { billingViewModel.loadPaymentChannels(forceRefresh = true) }
                                        )
                                    }
                                    BillingSubScreen.DETAIL -> {
                                        PaymentDetailScreen(
                                            state = billingState,
                                            onBackClick = {
                                                if (billingState.hasPendingPayment) {
                                                    currentNotification = InAppNotificationData(
                                                        message = "Pembayaran tersimpan di tab Transaksi. Anda bisa melanjutkannya kapan saja.",
                                                        type = NotificationType.INFO
                                                    )
                                                }
                                                currentSubScreen = BillingSubScreen.DASHBOARD
                                                selectedTab = MainTab.TRANSACTION
                                            },
                                            onCheckStatus = billingViewModel::checkPaymentStatus,
                                            onSaveStoreConfig = billingViewModel::saveStoreConfig,
                                            onShowNotification = { msg, type ->
                                                currentNotification = InAppNotificationData(message = msg, type = type)
                                            },
                                            onCreateNewPayment = {
                                                if (billingState.customerInfo != null) {
                                                    billingViewModel.loadPaymentChannels()
                                                    currentSubScreen = BillingSubScreen.CHANNELS
                                                } else {
                                                    currentSubScreen = BillingSubScreen.DASHBOARD
                                                }
                                            },
                                            onRefresh = { billingViewModel.refreshTransaction() }
                                        )
                                    }
                                }
                            }
                        }
                        MainTab.TRANSACTION -> {
                            TransactionScreen(
                                state = billingState,
                                onContinuePayment = {
                                    billingViewModel.refreshTransaction()
                                    selectedTab = MainTab.BILLING
                                    currentSubScreen = BillingSubScreen.DETAIL
                                },
                                onCheckStatus = {
                                    billingViewModel.checkPaymentStatus(
                                        billingState.currentPayment?.trxCode
                                            ?: billingState.pendingLocal?.trxCode ?: ""
                                    )
                                },
                                onCreateNewPayment = {
                                    selectedTab = MainTab.BILLING
                                    if (billingState.customerInfo != null) {
                                        billingViewModel.loadPaymentChannels()
                                        currentSubScreen = BillingSubScreen.CHANNELS
                                    } else {
                                        currentSubScreen = BillingSubScreen.DASHBOARD
                                    }
                                },
                                onGoCheckBill = {
                                    selectedTab = MainTab.BILLING
                                    currentSubScreen = BillingSubScreen.DASHBOARD
                                },
                                onPrintReceipt = {
                                    // Struk langsung dari tab Transaksi, tanpa mampir detail.
                                    showTransactionReceipt = true
                                },
                                onRefresh = { billingViewModel.refreshTransaction() },
                                onQueryChanged = billingViewModel::onQueryChanged,
                                onSubmitQuery = { billingViewModel.checkBill() }
                            )
                        }
                        MainTab.ACCOUNT -> {
                            AccountScreen(
                                state = authState,
                                onPhoneChanged = authViewModel::onPhoneChanged,
                                onPasswordChanged = authViewModel::onPasswordChanged,
                                onLoginClick = authViewModel::login,
                                onLogoutClick = {
                                    authViewModel.showLogoutConfirm(false)
                                    authViewModel.logout()
                                },
                                onRequestLogout = { authViewModel.showLogoutConfirm(true) },
                                onDismissLogout = { authViewModel.showLogoutConfirm(false) },
                                onRequestForgotPassword = { authViewModel.showForgotPassword(true) },
                                onDismissForgotPassword = { authViewModel.showForgotPassword(false) },
                                onSendResetPassword = { phone -> authViewModel.forgotPassword(phone) },
                                onRefresh = { authViewModel.loadProfileAndHistory() },
                                onLoadMoreHistory = { authViewModel.loadMoreHistory() },
                                onPayFromHistory = { historyItem ->
                                    val customerId = authState.profile?.customerId
                                        ?: authState.phoneInput
                                    if (customerId.isNotBlank()) {
                                        billingViewModel.onQueryChanged(customerId)
                                        billingViewModel.checkBill(customerId)
                                        selectedTab = MainTab.BILLING
                                        currentSubScreen = BillingSubScreen.DASHBOARD
                                    }
                                },
                                onRenewPackageClick = { userProfile ->
                                    val customerId = userProfile.customerId
                                        ?: userProfile.phoneNumber
                                        ?: ""
                                    if (customerId.isNotBlank()) {
                                        billingViewModel.onQueryChanged(customerId)
                                        billingViewModel.checkBill(customerId)
                                        selectedTab = MainTab.BILLING
                                        currentSubScreen = BillingSubScreen.DASHBOARD
                                    }
                                },
                                onCheckUpdateClick = { updateViewModel.checkForUpdate(manual = true) },
                                storeConfig = billingState.storeConfig,
                                onSaveStoreConfig = billingViewModel::saveStoreConfig,
                                onShowNotification = { msg, type ->
                                    currentNotification = InAppNotificationData(message = msg, type = type)
                                },
                                paymentChannels = billingState.paymentChannels,
                                onLoadPaymentChannels = { billingViewModel.loadPaymentChannels() },
                                hasNotificationPermission = hasNotificationPermission,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        showPermissionDialog = true
                                    }
                                }
                            )
                        }
                    }
                }
        }

        // Floating Capsule Navigation Bar (Animated Pill)
        if (showNavBar) {
            FloatingCapsuleNavBar(
                selectedTab = selectedTab,
                pendingCount = if (billingState.hasPendingPayment) 1 else 0,
                onTabSelected = { tab ->
                    selectedTab = tab
                    if (tab == MainTab.BILLING) {
                        currentSubScreen = BillingSubScreen.DASHBOARD
                    } else if (tab == MainTab.TRANSACTION) {
                        billingViewModel.refreshTransaction()
                    } else if (tab == MainTab.ACCOUNT) {
                        if (authState.isLoggedIn && authState.profile == null) {
                            authViewModel.loadProfileAndHistory()
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Custom In-App Floating Notification Banner (Tanpa Notif Bawaan OS)
        InAppNotificationBanner(
            notification = currentNotification,
            onDismiss = { currentNotification = null },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )
    }
    }

    LaunchedEffect(updateState.showChangelogDialog) {
        if (updateState.showChangelogDialog) {
            updateViewModel.syncExistingDownload(context)
        }
    }

    // In-App Update Changelog Modal
    if (updateState.showChangelogDialog && updateState.latestRelease != null) {
        ChangelogModal(
            release = updateState.latestRelease!!,
            isDownloading = updateState.isDownloading,
            downloadProgress = updateState.downloadProgress,
            isDownloaded = updateState.isDownloaded,
            downloadError = updateState.downloadError,
            onDismiss = { updateViewModel.showChangelog(false) },
            onUpdateClick = { updateViewModel.startDownloadAndInstall(context) }
        )
    }

    // Struk langsung dari tab Transaksi (keadaan LUNAS)
    if (showTransactionReceipt) {
        val payment = billingState.currentPayment
        val pending = billingState.pendingLocal
        val grandTotal = payment?.grandTotal ?: pending?.amount ?: 0.0
        val pkg = billingState.selectedPackage
            ?: billingState.customerInfo?.activeRegionalPackage
            ?: billingState.customerInfo?.regionalPackage
        val packagePrice = pkg?.price ?: grandTotal
        val channelFee = (grandTotal - packagePrice).coerceAtLeast(0.0)
        ReceiptPreviewModal(
            receiptData = ReceiptData(
                storeName = billingState.storeConfig.storeName,
                storeAddress = billingState.storeConfig.storeAddress,
                storePhone = billingState.storeConfig.storePhone,
                storeLogoPath = billingState.storeConfig.storeLogoUri,
                trxCode = payment?.trxCode ?: pending?.trxCode ?: "",
                paymentDate = java.text.SimpleDateFormat(
                    "dd MMM yyyy HH:mm",
                    java.util.Locale("id", "ID")
                ).format(java.util.Date()),
                customerId = billingState.customerInfo?.customerId
                    ?: pending?.customerId?.takeIf { it.isNotBlank() }
                    ?: pending?.customerQuery
                    ?: billingState.queryInput,
                customerName = billingState.customerInfo?.name ?: "",
                packageName = pkg?.packageInfo?.name ?: pkg?.name
                    ?: billingState.customerInfo?.packageDisplayName ?: "",
                billingPeriod = billingState.customerInfo?.activePackageExpireDate ?: "",
                billingPeriodLabel = "Jatuh Tempo",
                packageAmount = packagePrice,
                channelFee = channelFee,
                customAdminFee = billingState.storeConfig.customAdminFee,
                totalAmount = grandTotal + billingState.storeConfig.customAdminFee,
                paymentMethod = payment?.paymentMethod ?: pending?.paymentMethod ?: "",
                status = "LUNAS",
                footerMessage = billingState.storeConfig.storeFooter
            ),
            storeConfig = billingState.storeConfig,
            onDismiss = { showTransactionReceipt = false },
            onSaveStoreConfig = billingViewModel::saveStoreConfig,
            onShowNotification = { msg, type ->
                currentNotification = InAppNotificationData(message = msg, type = type)
            }
        )
    }

    // Modal Dialog Permintaan Izin Notifikasi Status Bar
    if (showPermissionDialog) {
        NotificationPermissionDialog(
            onDismiss = { showPermissionDialog = false },
            onRequestPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )
    }
}

@Composable
fun FloatingCapsuleNavBar(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    pendingCount: Int = 0
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                spotColor = PrimaryBlue.copy(alpha = 0.3f),
                ambientColor = PrimaryBlue.copy(alpha = 0.12f)
            ),
        shape = CircleShape,
        color = CardSurface,
        border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingNavItem(
                selected = selectedTab == MainTab.BILLING,
                onClick = { onTabSelected(MainTab.BILLING) },
                icon = Icons.Default.ReceiptLong,
                label = "Cek Tagihan"
            )

            Spacer(modifier = Modifier.width(4.dp))

            FloatingNavItem(
                selected = selectedTab == MainTab.TRANSACTION,
                onClick = { onTabSelected(MainTab.TRANSACTION) },
                icon = Icons.Default.History,
                label = "Transaksi",
                badgeCount = pendingCount
            )

            Spacer(modifier = Modifier.width(4.dp))

            FloatingNavItem(
                selected = selectedTab == MainTab.ACCOUNT,
                onClick = { onTabSelected(MainTab.ACCOUNT) },
                icon = Icons.Default.AccountCircle,
                label = "Akun"
            )
        }
    }
}

@Composable
private fun FloatingNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    badgeCount: Int = 0
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) PrimaryBlueLight else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) PrimaryBlueDark else TextSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navContent"
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
            if (badgeCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(AccentOrange),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
