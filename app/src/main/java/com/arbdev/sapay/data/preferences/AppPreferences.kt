package com.arbdev.sapay.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arbdev.sapay.data.model.StoreConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sapay_settings")

class AppPreferences(private val context: Context) {

    companion object {
        val KEY_SAVED_CUSTOMER_ID = stringPreferencesKey("saved_customer_id")
        val KEY_SAVED_CUSTOMER_NAME = stringPreferencesKey("saved_customer_name")
        val KEY_AUTH_TOKEN = stringPreferencesKey("auth_token")
        val KEY_USER_PHONE = stringPreferencesKey("user_phone")

        // Konfigurasi Toko & Nota
        val KEY_STORE_NAME = stringPreferencesKey("store_name")
        val KEY_STORE_ADDRESS = stringPreferencesKey("store_address")
        val KEY_STORE_PHONE = stringPreferencesKey("store_phone")
        val KEY_STORE_FOOTER = stringPreferencesKey("store_footer")
        val KEY_STORE_ADMIN_FEE = doublePreferencesKey("store_admin_fee")
        val KEY_STORE_LOGO_URI = stringPreferencesKey("store_logo_uri")

        // Transaksi pending (agar bisa dilanjutkan setelah aplikasi ditutup)
        val KEY_PENDING_TRX = stringPreferencesKey("pending_trx_code")
        val KEY_PENDING_METHOD = stringPreferencesKey("pending_method")
        val KEY_PENDING_AMOUNT = doublePreferencesKey("pending_amount")
        val KEY_PENDING_CUSTOMER_QUERY = stringPreferencesKey("pending_customer_query")
        val KEY_PENDING_CUSTOMER_ID = stringPreferencesKey("pending_customer_id")
        val KEY_PENDING_TIME = longPreferencesKey("pending_time")
        val KEY_PENDING_EXPIRY = longPreferencesKey("pending_expiry_millis")
        val KEY_PENDING_CREATED = longPreferencesKey("pending_created_millis")

        // Preferensi Printer Bluetooth
        val KEY_PRINTER_MAC = stringPreferencesKey("printer_mac")
        val KEY_PRINTER_NAME = stringPreferencesKey("printer_name")
        val KEY_PAPER_WIDTH_MM = intPreferencesKey("paper_width_mm")
    }

    val savedCustomerId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_SAVED_CUSTOMER_ID] ?: ""
    }

    val savedCustomerName: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_SAVED_CUSTOMER_NAME] ?: ""
    }

    val authToken: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_AUTH_TOKEN] ?: ""
    }

    val userPhone: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_USER_PHONE] ?: ""
    }

    val pendingPayment: Flow<PendingPaymentLocal?> = context.dataStore.data.map { preferences ->
        val trx = preferences[KEY_PENDING_TRX]
        if (trx.isNullOrBlank()) null else PendingPaymentLocal(
            trxCode = trx,
            paymentMethod = preferences[KEY_PENDING_METHOD] ?: "",
            amount = preferences[KEY_PENDING_AMOUNT] ?: 0.0,
            customerQuery = preferences[KEY_PENDING_CUSTOMER_QUERY] ?: "",
            customerId = preferences[KEY_PENDING_CUSTOMER_ID] ?: "",
            savedAtMillis = preferences[KEY_PENDING_TIME] ?: 0L,
            expiresAtMillis = preferences[KEY_PENDING_EXPIRY] ?: 0L,
            createdAtMillis = preferences[KEY_PENDING_CREATED] ?: 0L
        )
    }

    suspend fun savePendingPayment(pending: PendingPaymentLocal) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PENDING_TRX] = pending.trxCode
            preferences[KEY_PENDING_METHOD] = pending.paymentMethod
            preferences[KEY_PENDING_AMOUNT] = pending.amount
            preferences[KEY_PENDING_CUSTOMER_QUERY] = pending.customerQuery
            preferences[KEY_PENDING_CUSTOMER_ID] = pending.customerId
            preferences[KEY_PENDING_TIME] = pending.savedAtMillis
            preferences[KEY_PENDING_EXPIRY] = pending.expiresAtMillis
            preferences[KEY_PENDING_CREATED] = pending.createdAtMillis
        }
    }

    suspend fun clearPendingPayment() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_PENDING_TRX)
            preferences.remove(KEY_PENDING_METHOD)
            preferences.remove(KEY_PENDING_AMOUNT)
            preferences.remove(KEY_PENDING_CUSTOMER_QUERY)
            preferences.remove(KEY_PENDING_CUSTOMER_ID)
            preferences.remove(KEY_PENDING_TIME)
            preferences.remove(KEY_PENDING_EXPIRY)
            preferences.remove(KEY_PENDING_CREATED)
        }
    }

    val storeConfig: Flow<StoreConfig> = context.dataStore.data.map { preferences ->
        StoreConfig(
            storeName = preferences[KEY_STORE_NAME] ?: "SaPay / Starlite Outlet",
            storeAddress = preferences[KEY_STORE_ADDRESS] ?: "Layanan Pembayaran Resmi",
            storePhone = preferences[KEY_STORE_PHONE] ?: "-",
            storeFooter = preferences[KEY_STORE_FOOTER] ?: "Terima kasih atas pembayaran Anda. Simpan struk ini sebagai bukti pembayaran yang sah.",
            customAdminFee = preferences[KEY_STORE_ADMIN_FEE] ?: 2500.0,
            storeLogoUri = preferences[KEY_STORE_LOGO_URI],
            printerMac = preferences[KEY_PRINTER_MAC],
            printerName = preferences[KEY_PRINTER_NAME],
            paperWidthMm = if ((preferences[KEY_PAPER_WIDTH_MM] ?: 58) >= 80) 80 else 58
        )
    }

    suspend fun saveCustomerInfo(customerId: String, customerName: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SAVED_CUSTOMER_ID] = customerId
            preferences[KEY_SAVED_CUSTOMER_NAME] = customerName
        }
    }

    suspend fun saveAuthToken(token: String, phone: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_AUTH_TOKEN] = token
            preferences[KEY_USER_PHONE] = phone
        }
    }

    suspend fun clearAuth() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_AUTH_TOKEN)
            preferences.remove(KEY_USER_PHONE)
        }
    }

    suspend fun saveStoreConfig(config: StoreConfig) {
        context.dataStore.edit { preferences ->
            preferences[KEY_STORE_NAME] = config.storeName
            preferences[KEY_STORE_ADDRESS] = config.storeAddress
            preferences[KEY_STORE_PHONE] = config.storePhone
            preferences[KEY_STORE_FOOTER] = config.storeFooter
            preferences[KEY_STORE_ADMIN_FEE] = config.customAdminFee
            if (config.storeLogoUri != null) {
                preferences[KEY_STORE_LOGO_URI] = config.storeLogoUri
            } else {
                preferences.remove(KEY_STORE_LOGO_URI)
            }
            // Printer default dan lebar kertas ikut tersimpan (sebelumnya hilang).
            if (config.printerMac != null) {
                preferences[KEY_PRINTER_MAC] = config.printerMac
            } else {
                preferences.remove(KEY_PRINTER_MAC)
            }
            if (config.printerName != null) {
                preferences[KEY_PRINTER_NAME] = config.printerName
            } else {
                preferences.remove(KEY_PRINTER_NAME)
            }
            preferences[KEY_PAPER_WIDTH_MM] = if (config.paperWidthMm >= 80) 80 else 58
        }
    }

    suspend fun saveCustomAdminFee(fee: Double) {
        context.dataStore.edit { preferences ->
            preferences[KEY_STORE_ADMIN_FEE] = fee
        }
    }

    suspend fun savePrinterPreference(macAddress: String, name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PRINTER_MAC] = macAddress
            preferences[KEY_PRINTER_NAME] = name
        }
    }
}

data class PendingPaymentLocal(
    val trxCode: String,
    val paymentMethod: String,
    val amount: Double,
    val customerQuery: String,
    val customerId: String,
    val savedAtMillis: Long,
    val expiresAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L
)
