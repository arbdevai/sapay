package com.arbdev.sapay.data.repository

import com.arbdev.sapay.data.api.StarliteApi
import com.arbdev.sapay.data.model.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BillingRepository(private val api: StarliteApi) {

    suspend fun checkBill(payload: String): Result<MicrositeResponse> {
        return try {
            val response = api.checkMicrositeBill(MicrositeRequest(payload = payload))
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val errorMsg = parseApiError(response.code(), response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    suspend fun reactivateCustomer(payload: String): Result<Boolean> {
        return try {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
            }.format(Date())
            val response = api.reactiveCustomer(ReactiveCustomerRequest(billingDate = today, payload = payload))
            if (!response.isSuccessful) {
                val errorMsg = parseApiError(response.code(), response.errorBody()?.string())
                return Result.failure(Exception(errorMsg))
            }
            // Server pernah membalas error validasi dengan HTTP 201
            // ({"message":"Invalid time value"}), jadi HTTP 2xx saja tidak
            // cukup. Sukses hanya bila statusCode body (bila ada) 2xx dan
            // pesan tidak berbunyi error. Bentuk sukses asli belum teramati,
            // jadi pesan netral/positif tanpa kata error tetap diterima.
            val body = response.body()
            val bodyStatus = body?.statusCode
            val message = body?.message?.trim().orEmpty()
            val errorText = body?.error?.trim().orEmpty()
            val lower = (message + " " + errorText).lowercase()
            val looksLikeError = listOf(
                "invalid", "error", "gagal", "failed", "not found",
                "tidak ditemukan", "tidak valid", "ditolak",
                "unauthorized", "forbidden"
            ).any { lower.contains(it) }
            if ((bodyStatus != null && bodyStatus !in 200..299) || looksLikeError) {
                val friendly = when {
                    message.isNotBlank() && !message.equals("Invalid time value", ignoreCase = true) -> message
                    else -> "Reaktivasi gagal diproses server. Silakan coba lagi atau hubungi Starlite."
                }
                Result.failure(Exception(friendly))
            } else {
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    suspend fun getAvailablePackages(customerId: String?, mitraId: String?): Result<List<RegionalPackage>> {
        return try {
            val response = api.getChangePackageList(customerId = customerId, mitraId = mitraId)
            val wrapper = response.body()?.wrapper
            if (response.isSuccessful && wrapper != null) {
                val combined = (wrapper.reguler + wrapper.sme)
                    .filter { !it.isHidden }
                    .map { pkg ->
                        if (pkg.name.isNullOrBlank()) pkg.copy(name = pkg.displayName) else pkg
                    }
                Result.success(combined)
            } else {
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    suspend fun getBanners(): Result<List<BannerItem>> {
        return try {
            // Server memaginasi banner (pageSize 10, totalPages teramati 2);
            // ambil semua halaman dengan batas wajar agar tidak ada yang hilang.
            val all = mutableListOf<BannerItem>()
            var page = 1
            var totalPages = 1
            while (page <= totalPages && page <= 5) {
                val response = api.getBanners(page = page, pageSize = 10)
                val body = response.body()
                if (!response.isSuccessful || body == null) break
                all.addAll(body.items)
                totalPages = body.totalPages ?: 1
                if (body.items.isEmpty()) break
                page++
            }
            val now = System.currentTimeMillis()
            val list = all
                .distinctBy { it.id ?: (it.name.orEmpty() + it.bestImageUrl.orEmpty()) }
                .filter { it.status == "publish" || it.status == null }
                .filter { banner -> isBannerActive(banner.startDate, banner.endDate, now) }
            if (list.isNotEmpty()) {
                Result.success(list)
            } else {
                Result.success(defaultPromoBanners)
            }
        } catch (e: Exception) {
            Result.success(defaultPromoBanners)
        }
    }

    private fun isBannerActive(startRaw: String?, endRaw: String?, now: Long): Boolean {
        val start = parseBannerDate(startRaw, endOfDay = false)
        val end = parseBannerDate(endRaw, endOfDay = true)
        if (start != null && now < start) return false
        if (end != null && now > end) return false
        return true
    }

    private fun parseBannerDate(raw: String?, endOfDay: Boolean): Long? {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return null
        val jakarta = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.isLenient = false
                format.timeZone = jakarta
                val parsed = format.parse(value) ?: continue
                return if (endOfDay && pattern == "yyyy-MM-dd") {
                    parsed.time + (24L * 60 * 60 * 1000 - 1000)
                } else {
                    parsed.time
                }
            } catch (_: Exception) {
                // coba pola berikutnya
            }
        }
        return null
    }

    suspend fun getPaymentChannels(): Result<List<PaymentChannelGroup>> {
        return try {
            val response = api.getPaymentChannels()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.groups)
            } else {
                val errorMsg = parseApiError(response.code(), response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    suspend fun createPayment(
        customerId: String,
        regionalPackageId: String?,
        channelId: String
    ): Result<HandlePaymentResponse> {
        return try {
            val response = api.handleCustomerPayment(
                HandlePaymentRequest(
                    paymentChannelId = channelId,
                    regionalPackageId = regionalPackageId,
                    customerId = customerId
                )
            )
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                val errorMsg = parseApiError(response.code(), response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    suspend fun getCurrentPayment(customerId: String): Result<CurrentPaymentResult> {
        return try {
            val response = api.getCurrentPayment(CurrentPaymentRequest(customerId = customerId))
            val payment = response.body()?.payment
            if (response.isSuccessful && payment != null) {
                Result.success(payment)
            } else {
                val errorMsg = parseApiError(response.code(), response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    suspend fun checkPaymentStatus(trxCode: String, customerId: String): Result<PaymentCheckStatusResult> {
        return try {
            val response = api.checkPaymentStatus(
                CheckStatusRequest(
                    trxCode = trxCode,
                    customerId = customerId
                )
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                fun statusOf(el: kotlinx.serialization.json.JsonElement?): String? = when (el) {
                    is JsonObject -> (el["payment_status"] as? JsonPrimitive)?.content
                    is JsonPrimitive -> if (el.isString) el.content else null
                    else -> null
                }
                val rootObj = body as? JsonObject
                val status = statusOf(body) ?: statusOf(rootObj?.get("data")) ?: statusOf(rootObj?.get("result")) ?: statusOf(rootObj?.get("customer"))
                val isSettle = status?.equals("settle", ignoreCase = true) == true ||
                        status?.equals("success", ignoreCase = true) == true ||
                        status?.equals("paid", ignoreCase = true) == true
                Result.success(
                    PaymentCheckStatusResult(
                        isSettled = isSettle,
                        paymentStatus = status,
                        message = (rootObj?.get("message") as? JsonPrimitive)?.content
                    )
                )
            } else {
                val errorMsg = parseApiError(response.code(), response.errorBody()?.string())
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(formatNetworkException(e))
        }
    }

    private fun parseApiError(responseCode: Int, errorBody: String?): String {
        val serverMessage = try {
            if (errorBody.isNullOrBlank()) null
            else JSONObject(errorBody.trim()).optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        if (serverMessage != null && serverMessage.contains("platform", ignoreCase = true)) {
            return "Layanan ini belum bisa diproses dari aplikasi. Silakan gunakan website Starlite atau hubungi layanan pelanggan Starlite."
        }
        when (responseCode) {
            502, 503, 504 -> return "Server Starlite sedang dalam pemeliharaan (Maintenance). Silakan coba beberapa saat lagi."
            500 -> return "Terjadi gangguan sistem pada server Starlite. Silakan coba kembali sesaat lagi."
            401, 403 -> return "Akses ke server Starlite dibatasi atau sesi telah berakhir. Silakan coba kembali."
            404 -> return "Layanan Starlite yang diminta tidak ditemukan."
        }

        if (errorBody.isNullOrBlank()) {
            return "Terjadi kendala pada server (Status: $responseCode)"
        }

        val trimmed = errorBody.trim()
        if (trimmed.startsWith("<") || trimmed.contains("<html", ignoreCase = true) ||
            trimmed.contains("bad gateway", ignoreCase = true) || trimmed.contains("cloudflare", ignoreCase = true)) {
            return "Server Starlite sedang dalam pemeliharaan (Maintenance). Silakan coba beberapa saat lagi."
        }

        return try {
            val json = JSONObject(trimmed)
            json.optString("message", json.optString("error", "Gagal memproses permintaan"))
        } catch (_: Exception) {
            "Gagal memproses respons dari server Starlite"
        }
    }

    private fun formatNetworkException(e: Throwable): Exception {
        val msg = e.message ?: ""
        val friendlyMessage = when {
            e is java.net.SocketTimeoutException -> "Koneksi ke server Starlite terputus (Timeout). Periksa sinyal internet Anda."
            e is java.net.UnknownHostException || e is java.net.ConnectException -> "Tidak dapat terhubung ke server Starlite. Periksa koneksi internet Anda."
            msg.contains("502") || msg.contains("503") || msg.contains("504") || msg.contains("Bad Gateway", ignoreCase = true) ->
                "Server Starlite sedang dalam pemeliharaan (Maintenance). Silakan coba beberapa saat lagi."
            msg.contains("Unexpected JSON", ignoreCase = true) ->
                "Format data dari server Starlite sedang disesuaikan. Silakan coba kembali nanti."
            msg.isNotBlank() -> msg
            else -> "Terjadi kendala jaringan. Silakan coba beberapa saat lagi."
        }
        return Exception(friendlyMessage, e)
    }
}
