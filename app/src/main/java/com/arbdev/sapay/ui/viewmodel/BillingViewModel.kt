package com.arbdev.sapay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arbdev.sapay.data.model.*
import com.arbdev.sapay.data.preferences.AppPreferences
import com.arbdev.sapay.data.preferences.PendingPaymentLocal
import com.arbdev.sapay.data.repository.BillingRepository
import com.arbdev.sapay.ui.util.PaymentTimeUtil
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class BillingUiState(
    val queryInput: String = "",
    val isLoading: Boolean = false,
    val customerInfo: CustomerInfo? = null,
    val selectedPackage: RegionalPackage? = null,
    val availablePackages: List<RegionalPackage> = emptyList(),
    val dataToken: String? = null,
    val errorMessage: String? = null,
    val needsReactivation: Boolean = false,
    val isReactivating: Boolean = false,
    val isDataConfirmed: Boolean = false,
    val paymentChannels: List<PaymentChannelGroup> = emptyList(),
    val selectedChannel: PaymentChannelItem? = null,
    val currentPayment: CurrentPaymentResult? = null,
    val isCheckingStatus: Boolean = false,
    val isPaymentSuccess: Boolean = false,
    val statusMessage: String? = null,
    val storeConfig: StoreConfig = StoreConfig(),
    val banners: List<BannerItem> = defaultPromoBanners,
    val isLoadingBanners: Boolean = false,
    val pendingLocal: PendingPaymentLocal? = null,
    val isLoadingTransaction: Boolean = false
) {
    /** Batas waktu server (milis), dari transaksi berjalan atau simpanan lokal. */
    val paymentExpiryMillis: Long?
        get() {
            val fromServer = PaymentTimeUtil.parseToMillis(currentPayment?.expiryRaw)
            if (fromServer != null) return fromServer
            val local = pendingLocal
            if (local != null && local.expiresAtMillis > 0L &&
                (currentPayment == null || currentPayment.trxCode == local.trxCode)
            ) return local.expiresAtMillis
            return null
        }

    /** Waktu transaksi dibuat menurut server (milis), bila dikirim. */
    val paymentCreatedMillis: Long?
        get() {
            val fromServer = PaymentTimeUtil.parseToMillis(currentPayment?.createdRaw)
            if (fromServer != null) return fromServer
            val local = pendingLocal
            if (local != null && local.createdAtMillis > 0L &&
                (currentPayment == null || currentPayment.trxCode == local.trxCode)
            ) return local.createdAtMillis
            return null
        }

    /** Sudah lewat batas waktu server, tetapi status server belum lunas. */
    val isLocallyExpired: Boolean
        get() {
            if (isPaymentSuccess || isSettledStatus(currentPayment?.paymentStatus)) return false
            val expiry = paymentExpiryMillis ?: return false
            return expiry <= System.currentTimeMillis()
        }

    val hasPendingPayment: Boolean
        get() {
            if (isPaymentSuccess) return false
            if (isSettledStatus(currentPayment?.paymentStatus)) return false
            if (isExpiredStatus(currentPayment?.paymentStatus)) return false
            if (isLocallyExpired) return false
            val hasCurrent = currentPayment != null && !currentPayment.trxCode.isNullOrBlank()
            return hasCurrent || pendingLocal != null
        }

    /**
     * Apakah pembayaran pending yang ada memblokir pembuatan pembayaran baru
     * untuk [customer]. Pending pelanggan lain tidak memblokir. Bila identitas
     * pending tidak bisa dipastikan, pilih aman: blokir.
     */
    fun pendingBlocksCustomer(customer: CustomerInfo?): Boolean {
        if (!hasPendingPayment || customer == null) return false
        val pendingIds = listOfNotNull(
            currentPayment?.customerIdString,
            pendingLocal?.customerId?.ifBlank { null },
            pendingLocal?.customerQuery?.ifBlank { null }
        ).map { normalizeIdentity(it) }.filter { it.isNotBlank() }.toSet()
        if (pendingIds.isEmpty()) return true
        val customerIds = listOfNotNull(
            customer.id, customer.customerId, customer.phoneNumber
        ).map { normalizeIdentity(it) }.filter { it.isNotBlank() }.toSet()
        if (customerIds.isEmpty()) return true
        return pendingIds.intersect(customerIds).isNotEmpty()
    }
}

/** Samakan bentuk ID/nomor: buang pemisah, nomor HP +62/62 menjadi 0. */
fun normalizeIdentity(raw: String): String {
    var value = raw.trim().lowercase().replace(Regex("[\\s\\-().]"), "")
    if (value.startsWith("+62")) value = "0" + value.drop(3)
    else if (value.startsWith("62") && value.length >= 11 && value.all { it.isDigit() }) {
        value = "0" + value.drop(2)
    }
    return value
}

fun isSettledStatus(status: String?): Boolean =
    status.equals("settle", true) || status.equals("success", true) || status.equals("paid", true)

fun isExpiredStatus(status: String?): Boolean {
    val v = status?.lowercase() ?: return false
    return v.contains("expire") || v.contains("cancel") || v.contains("fail") || v.contains("deny") || v.contains("dismantle")
}

class BillingViewModel(
    private val repository: BillingRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    /** Anti double-tap/race: satu request buat pembayaran dalam satu waktu. */
    private val processPaymentInFlight = AtomicBoolean(false)

    init {
        observePendingPayment()
        watchPaymentExpiry()
        loadSavedCustomer()
        observeStoreConfig()
        loadBanners()
    }

    private fun observePendingPayment() {
        viewModelScope.launch {
            preferences.pendingPayment.collect { pending ->
                _uiState.value = _uiState.value.copy(pendingLocal = pending)
            }
        }
    }

    private suspend fun persistPending(payment: CurrentPaymentResult) {
        val trx = payment.trxCode
        if (trx.isNullOrBlank()) return
        if (isSettledStatus(payment.paymentStatus) || isExpiredStatus(payment.paymentStatus)) {
            preferences.clearPendingPayment()
            return
        }
        val expiryMillis = PaymentTimeUtil.parseToMillis(payment.expiryRaw)
        if (expiryMillis != null && expiryMillis <= System.currentTimeMillis()) {
            preferences.clearPendingPayment()
            return
        }
        val customer = _uiState.value.customerInfo
        preferences.savePendingPayment(
            PendingPaymentLocal(
                trxCode = trx,
                paymentMethod = payment.paymentMethod ?: "",
                amount = payment.grandTotal ?: 0.0,
                customerQuery = customer?.customerId ?: customer?.phoneNumber
                    ?: _uiState.value.pendingLocal?.customerQuery
                    ?: _uiState.value.queryInput.trim(),
                customerId = payment.customerIdString ?: customer?.id
                    ?: _uiState.value.pendingLocal?.customerId ?: "",
                savedAtMillis = System.currentTimeMillis(),
                expiresAtMillis = expiryMillis ?: _uiState.value.pendingLocal
                    ?.takeIf { it.trxCode == trx }?.expiresAtMillis ?: 0L,
                createdAtMillis = PaymentTimeUtil.parseToMillis(payment.createdRaw)
                    ?: _uiState.value.pendingLocal
                        ?.takeIf { it.trxCode == trx }?.createdAtMillis ?: 0L
            )
        )
    }

    /** Status lunas server menang; lewat batas waktu lokal ditandai kedaluwarsa. */
    private fun normalizePayment(payment: CurrentPaymentResult): CurrentPaymentResult {
        if (isSettledStatus(payment.paymentStatus)) return payment
        val expiry = PaymentTimeUtil.parseToMillis(payment.expiryRaw)
        return if (expiry != null && expiry <= System.currentTimeMillis() &&
            !isExpiredStatus(payment.paymentStatus)
        ) payment.copy(paymentStatus = "expired") else payment
    }

    /**
     * Pantau batas waktu: lewat expiry, pending lokal dibersihkan (badge hilang,
     * guard anti-double terlepas) dan transaksi ditandai KEDALUWARSA agar tombol
     * Buat Pembayaran Baru muncul. Lunas dari server tidak pernah ditimpa.
     */
    private fun watchPaymentExpiry() {
        viewModelScope.launch {
            while (true) {
                expirePendingIfNeeded()
                delay(30_000L)
            }
        }
    }

    private suspend fun expirePendingIfNeeded() {
        val state = _uiState.value
        if (state.isPaymentSuccess || isSettledStatus(state.currentPayment?.paymentStatus)) return
        if (!state.isLocallyExpired) return
        val pending = state.pendingLocal
        val expiredPayment = when {
            state.currentPayment != null ->
                state.currentPayment.copy(paymentStatus = "expired")
            pending != null -> CurrentPaymentResult(
                trxCode = pending.trxCode,
                paymentMethod = pending.paymentMethod,
                paymentStatus = "expired",
                grandTotal = pending.amount,
                customerIdRaw = pending.customerId.ifBlank { null }?.let { JsonPrimitive(it) },
                expiresAt = pending.expiresAtMillis.takeIf { it > 0L }
                    ?.let { JsonPrimitive(it.toString()) },
                createdAt = pending.createdAtMillis.takeIf { it > 0L }
                    ?.let { JsonPrimitive(it.toString()) }
            )
            else -> null
        }
        preferences.clearPendingPayment()
        _uiState.value = _uiState.value.copy(currentPayment = expiredPayment)
    }

    /** Ambil transaksi aktif dari server (kode yang sama, bukan transaksi baru). */
    fun refreshTransaction() {
        val customerId = _uiState.value.customerInfo?.id
            ?: _uiState.value.currentPayment?.customerIdString
            ?: _uiState.value.pendingLocal?.customerId?.ifBlank { null }
        if (customerId.isNullOrBlank()) {
            // Belum tahu ID internal: cek tagihan dulu, checkBill akan mengambil transaksi aktif.
            val q = _uiState.value.pendingLocal?.customerQuery?.ifBlank { null }
                ?: _uiState.value.queryInput.trim().ifBlank { null }
            if (q != null) checkBill(q)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingTransaction = true)
            repository.getCurrentPayment(customerId).fold(
                onSuccess = { rawPayment ->
                    val payment = normalizePayment(rawPayment)
                    _uiState.value = _uiState.value.copy(
                        isLoadingTransaction = false,
                        currentPayment = payment,
                        isPaymentSuccess = _uiState.value.isPaymentSuccess || isSettledStatus(payment.paymentStatus)
                    )
                    persistPending(payment)
                },
                onFailure = {
                    // Gagal ambil (offline/server): pending lokal tetap disimpan, jangan dihapus.
                    _uiState.value = _uiState.value.copy(isLoadingTransaction = false)
                }
            )
        }
    }

    private fun observeStoreConfig() {
        viewModelScope.launch {
            preferences.storeConfig.collect { config ->
                _uiState.value = _uiState.value.copy(storeConfig = config)
            }
        }
    }

    fun saveStoreConfig(config: StoreConfig) {
        viewModelScope.launch {
            preferences.saveStoreConfig(config)
        }
    }

    fun setStatusMessage(msg: String) {
        _uiState.value = _uiState.value.copy(statusMessage = msg)
    }

    fun loadBanners() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingBanners = true)
            val result = repository.getBanners()
            result.fold(
                onSuccess = { bannerList ->
                    _uiState.value = _uiState.value.copy(
                        banners = if (bannerList.isNotEmpty()) bannerList else defaultPromoBanners,
                        isLoadingBanners = false
                    )
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(
                        banners = defaultPromoBanners,
                        isLoadingBanners = false
                    )
                }
            )
        }
    }

    private fun loadSavedCustomer() {
        viewModelScope.launch {
            val savedId = preferences.savedCustomerId.first()
            if (savedId.isNotBlank()) {
                _uiState.value = _uiState.value.copy(queryInput = savedId)
                checkBill(savedId)
            }
        }
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.value = _uiState.value.copy(
            queryInput = newQuery,
            errorMessage = null,
            needsReactivation = false
        )
    }

    fun onConfirmCheckboxChanged(checked: Boolean) {
        _uiState.value = _uiState.value.copy(isDataConfirmed = checked)
    }

    fun onSelectPackage(pkg: RegionalPackage) {
        _uiState.value = _uiState.value.copy(selectedPackage = pkg)
    }

    fun checkBill(query: String? = null) {
        val payload = (query ?: _uiState.value.queryInput).trim()
        if (payload.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Nomor Pelanggan Harus Diisi!")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                needsReactivation = false,
                customerInfo = null,
                isDataConfirmed = false
            )
            val result = repository.checkBill(payload)
            result.fold(
                onSuccess = { response ->
                    val customer = response.customerInfo
                    if (customer != null) {
                        val initialPackage = customer.regionalPackage ?: customer.activeRegionalPackage
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            customerInfo = customer,
                            selectedPackage = initialPackage,
                            dataToken = response.data,
                            errorMessage = null
                        )

                        val idToSave = customer.customerId ?: customer.phoneNumber ?: payload
                        val nameToSave = customer.name ?: ""
                        preferences.saveCustomerInfo(idToSave, nameToSave)

                        // Fetch available packages for this customer
                        fetchAvailablePackages(customer.customerId, customer.mitraId)
                        // Ambil transaksi aktif agar pembayaran pending lama ketemu lagi
                        customer.id?.let { refreshTransactionFor(it) }
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = response.message ?: "Customer tidak ditemukan"
                        )
                    }
                },
                onFailure = { error ->
                    val msg = error.message ?: "Gagal memverifikasi pelanggan"
                    if (msg.contains("reaktivasi", ignoreCase = true)) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            needsReactivation = true,
                            errorMessage = msg
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = msg
                        )
                    }
                }
            )
        }
    }

    private fun refreshTransactionFor(customerId: String) {
        viewModelScope.launch {
            repository.getCurrentPayment(customerId).onSuccess { rawPayment ->
                val payment = normalizePayment(rawPayment)
                if (!payment.trxCode.isNullOrBlank()) {
                    _uiState.value = _uiState.value.copy(
                        currentPayment = payment,
                        isPaymentSuccess = _uiState.value.isPaymentSuccess || isSettledStatus(payment.paymentStatus)
                    )
                    persistPending(payment)
                }
            }
        }
    }

    private fun fetchAvailablePackages(customerId: String?, mitraId: String?) {
        viewModelScope.launch {
            val result = repository.getAvailablePackages(customerId, mitraId)
            result.onSuccess { packages ->
                if (packages.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(availablePackages = packages)
                }
            }
        }
    }

    fun reactivateCustomer() {
        val payload = _uiState.value.queryInput.trim()
        if (payload.isBlank()) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isReactivating = true, errorMessage = null)
            val result = repository.reactivateCustomer(payload)
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isReactivating = false,
                        needsReactivation = false,
                        statusMessage = "Akun berhasil direaktivasi."
                    )
                    // Automatically re-check bill as on the web
                    checkBill(payload)
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isReactivating = false,
                        errorMessage = error.message ?: "Gagal mereaktivasi akun"
                    )
                }
            )
        }
    }

    fun dismissReactivation() {
        _uiState.value = _uiState.value.copy(needsReactivation = false)
    }

    fun loadPaymentChannels(forceRefresh: Boolean = false) {
        if (!forceRefresh && _uiState.value.paymentChannels.isNotEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = repository.getPaymentChannels()
            result.fold(
                onSuccess = { groups ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        paymentChannels = groups
                    )
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Gagal memuat metode pembayaran"
                    )
                }
            )
        }
    }

    fun selectChannel(channel: PaymentChannelItem) {
        _uiState.value = _uiState.value.copy(selectedChannel = channel)
    }

    fun processPayment(onReadyToPay: () -> Unit) {
        val customer = _uiState.value.customerInfo ?: return

        // Anti-double: pembayaran sebelumnya untuk pelanggan yang sama masih
        // aktif -> jangan buat transaksi baru, arahkan ke kode yang berjalan.
        if (_uiState.value.pendingBlocksCustomer(customer)) {
            _uiState.value = _uiState.value.copy(
                statusMessage = "Pembayaran sebelumnya masih aktif, selesaikan atau tunggu kedaluwarsa."
            )
            onReadyToPay()
            return
        }

        val channel = _uiState.value.selectedChannel ?: return
        val packageId = _uiState.value.selectedPackage?.id
            ?: customer.regionalPackage?.id
            ?: customer.activeRegionalPackage?.id

        // Anti double-tap/race: klik berulang tidak melahirkan request kedua.
        if (!processPaymentInFlight.compareAndSet(false, true)) return

        viewModelScope.launch {
            try {
                // Lewat batas waktu: bersihkan pending lama, guard terlepas.
                expirePendingIfNeeded()
                _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
                val result = repository.createPayment(
                    customerId = customer.id ?: "",
                    regionalPackageId = packageId,
                    channelId = channel.id
                )

                result.fold(
                    onSuccess = { response ->
                        if (response.message == "Tagihan sudah lunas.") {
                            preferences.clearPendingPayment()
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                isPaymentSuccess = true,
                                statusMessage = "Tagihan sudah lunas."
                            )
                        } else {
                            // Fetch active payment transaction
                            val currResult = repository.getCurrentPayment(customer.id ?: "")
                            currResult.fold(
                                onSuccess = { rawPayment ->
                                    val paymentData = normalizePayment(rawPayment)
                                    _uiState.value = _uiState.value.copy(
                                        isLoading = false,
                                        currentPayment = paymentData,
                                        isPaymentSuccess = false
                                    )
                                    persistPending(paymentData)
                                    onReadyToPay()
                                },
                                onFailure = { error ->
                                    _uiState.value = _uiState.value.copy(
                                        isLoading = false,
                                        errorMessage = error.message ?: "Gagal memuat rincian transaksi"
                                    )
                                }
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Gagal memproses metode pembayaran"
                        )
                    }
                )
            } finally {
                processPaymentInFlight.set(false)
            }
        }
    }

    fun checkPaymentStatus(trxCode: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCheckingStatus = true, errorMessage = null)
            val currentPay = _uiState.value.currentPayment
            val customer = _uiState.value.customerInfo
            val targetTrx = trxCode.ifBlank { currentPay?.trxCode ?: "" }
            val customerId = currentPay?.customerIdString
                ?: customer?.id
                ?: _uiState.value.pendingLocal?.customerId
                ?: ""
            val effectiveTrx = targetTrx.ifBlank { _uiState.value.pendingLocal?.trxCode ?: "" }
            val customerQuery = customer?.customerId
                ?: customer?.phoneNumber
                ?: _uiState.value.queryInput.trim()

            // 1. Call official check-payment-status API with trx_code and customer_id
            val statusResult = repository.checkPaymentStatus(effectiveTrx, customerId)
            var settled = statusResult.getOrNull()?.isSettled == true

            // 2. Also check current-payment transaction
            if (!settled && customerId.isNotBlank()) {
                val currentResult = repository.getCurrentPayment(customerId)
                currentResult.onSuccess { active ->
                    if (active.paymentStatus.equals("settle", ignoreCase = true) ||
                        active.paymentStatus.equals("success", ignoreCase = true)
                    ) {
                        settled = true
                        _uiState.value = _uiState.value.copy(currentPayment = active)
                    }
                }
            }

            // 3. Fallback verification via bill check if transaction is closed or settled
            if (!settled && customerQuery.isNotBlank()) {
                val billResult = repository.checkBill(customerQuery)
                billResult.onSuccess { billResp ->
                    val msg = billResp.message?.lowercase() ?: ""
                    if (msg.contains("lunas") || msg.contains("tidak ada tagihan")) {
                        settled = true
                    }
                }
            }

            val serverExpired = !settled &&
                (isExpiredStatus(statusResult.getOrNull()?.paymentStatus) ||
                    isExpiredStatus(_uiState.value.currentPayment?.paymentStatus) ||
                    _uiState.value.isLocallyExpired)

            if (settled) {
                preferences.clearPendingPayment()
                _uiState.value = _uiState.value.copy(
                    isCheckingStatus = false,
                    isPaymentSuccess = true,
                    currentPayment = _uiState.value.currentPayment?.copy(paymentStatus = "settle"),
                    statusMessage = "Pembayaran Berhasil! Tagihan Anda telah lunas."
                )
            } else if (serverExpired) {
                preferences.clearPendingPayment()
                _uiState.value = _uiState.value.copy(
                    isCheckingStatus = false,
                    currentPayment = _uiState.value.currentPayment
                        ?.copy(paymentStatus = "expired"),
                    statusMessage = "Kode pembayaran sudah kedaluwarsa. Silakan buat pembayaran baru."
                )
            } else {
                val errMsg = statusResult.exceptionOrNull()?.message
                _uiState.value = _uiState.value.copy(
                    isCheckingStatus = false,
                    statusMessage = if (errMsg.isNullOrBlank()) {
                        "Status diperbarui. Pembayaran belum terkonfirmasi, silakan selesaikan pembayaran."
                    } else {
                        errMsg
                    }
                )
            }
        }
    }

    fun resetPaymentFlow() {
        _uiState.value = _uiState.value.copy(
            selectedChannel = null,
            currentPayment = null,
            isPaymentSuccess = false,
            errorMessage = null,
            statusMessage = null
        )
    }
}
