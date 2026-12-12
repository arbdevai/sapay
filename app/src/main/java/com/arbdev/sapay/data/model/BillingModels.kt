package com.arbdev.sapay.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class MicrositeRequest(
    @SerialName("payload") val payload: String
)

@Serializable
data class ReactiveCustomerRequest(
    @SerialName("billing_date") val billingDate: String,
    @SerialName("payload") val payload: String
)

@Serializable
data class ReactiveCustomerResponse(
    @SerialName("statusCode") val statusCode: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("data") val data: JsonElement? = null,
    @SerialName("result") val result: JsonElement? = null
)

@Serializable
data class InnerPackage(
    @SerialName("id") val id: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("package_name") val packageName: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("type") val type: String? = null
) {
    val displayName: String?
        get() = listOf(name, packageName, productName, title)
            .firstOrNull { !it.isNullOrBlank() }
}

@Serializable
data class RegionalPackage(
    @SerialName("id") val id: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("price") val price: Double? = null,
    @SerialName("speed_up_to") val speedUpTo: String? = null,
    @SerialName("duration") val duration: Int? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("package_id") val packageInfo: InnerPackage? = null,
    @SerialName("package_name") val packageName: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("title") val title: String? = null,
    // JsonElement: server mengirim boolean, tapi toleran bila berubah jadi 0/1/"true".
    @SerialName("is_hide") val isHideRaw: JsonElement? = null,
    // Semantik discount belum terbukti (nominal/persen), jadi hanya dimodelkan,
    // tidak dipakai mengurangi harga tampil agar tidak mengarang potongan.
    @SerialName("discount") val discountRaw: JsonElement? = null
) {
    val isHidden: Boolean
        get() {
            val prim = isHideRaw as? kotlinx.serialization.json.JsonPrimitive ?: return false
            return prim.content.equals("true", ignoreCase = true) || prim.content == "1"
        }

    /** Nama paket: level atas sering kosong, nama asli ada di package_id.name. */
    val displayName: String?
        get() = listOf(name, packageName, productName, title)
            .firstOrNull { !it.isNullOrBlank() }
            ?: packageInfo?.displayName
}

@Serializable
data class CustomerInfo(
    @SerialName("id") val id: String? = null,
    @SerialName("customer_id") val customerId: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("address") val address: String? = null,
    @SerialName("mitra_id") val mitraId: String? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("active_package_expire_date") val activePackageExpireDate: String? = null,
    @SerialName("settlement_date") val settlementDate: String? = null,
    @SerialName("regional_package_id") val regionalPackage: RegionalPackage? = null,
    @SerialName("active_regional_package_id") val activeRegionalPackage: RegionalPackage? = null,
    // Kandidat nama paket tambahan (pembacaan saja, request tidak berubah).
    // Profil terbukti memakai active_package_id objek/string; microsite
    // diduga mengirim bentuk serupa sehingga nama paket tampil kosong.
    @SerialName("active_package_id") val activePackageRaw: JsonElement? = null,
    @SerialName("package_name") val packageName: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("internet_package") val internetPackageRaw: JsonElement? = null,
    @SerialName("package") val packageRaw: JsonElement? = null
) {
    /** Nama paket dari kandidat mana pun yang dikirim server; null bila tidak ada. */
    val packageDisplayName: String?
        get() {
            fun fromElement(element: JsonElement?): String? {
                return when (element) {
                    is kotlinx.serialization.json.JsonPrimitive ->
                        element.content.takeIf { element.isString && it.isNotBlank() }
                    is kotlinx.serialization.json.JsonObject -> {
                        val direct = listOf("name", "package_name", "product_name", "title")
                            .firstNotNullOfOrNull { key ->
                                (element[key] as? kotlinx.serialization.json.JsonPrimitive)
                                    ?.content?.takeIf { it.isNotBlank() }
                            }
                        direct ?: fromElement(element["package_id"])
                    }
                    else -> null
                }
            }
            return regionalPackage?.displayName
                ?: activeRegionalPackage?.displayName
                ?: packageName?.takeIf { it.isNotBlank() }
                ?: productName?.takeIf { it.isNotBlank() }
                ?: fromElement(activePackageRaw)
                ?: fromElement(internetPackageRaw)
                ?: fromElement(packageRaw)
        }
}

@Serializable
data class MicrositeResponse(
    @SerialName("statusCode") val statusCode: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("customer") val customer: CustomerInfo? = null,
    @SerialName("result") val resultCustomer: CustomerInfo? = null,
    @SerialName("data") val data: String? = null
) {
    /** Amplop server tidak konsisten; pelanggan bisa di customer atau result. */
    val customerInfo: CustomerInfo?
        get() = customer ?: resultCustomer
}

@Serializable
data class PackageWrapper(
    @SerialName("reguler") val reguler: List<RegionalPackage> = emptyList(),
    @SerialName("sme") val sme: List<RegionalPackage> = emptyList()
)

@Serializable
data class ChangePackageListResponse(
    @SerialName("statusCode") val statusCode: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("result") val result: PackageWrapper? = null,
    @SerialName("data") val data: PackageWrapper? = null
) {
    val wrapper: PackageWrapper?
        get() = result ?: data
}

@Serializable
data class PaymentChannelsResponse(
    @SerialName("statusCode") val statusCode: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("data") val data: List<PaymentChannelGroup> = emptyList(),
    @SerialName("result") val result: List<PaymentChannelGroup> = emptyList()
) {
    val groups: List<PaymentChannelGroup>
        get() = data.ifEmpty { result }
}

@Serializable
data class PaymentChannelGroup(
    @SerialName("id") val id: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("payment_channel") val paymentChannels: List<PaymentChannelItem> = emptyList()
)

@Serializable
data class PaymentChannelItem(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("code_bank") val codeBank: String? = null,
    @SerialName("channel_image") val channelImage: String? = null,
    @SerialName("fee_type") val feeType: String? = null,
    @SerialName("fee_flat") val feeFlat: String? = null,
    @SerialName("fee_percent") val feePercent: String? = null,
    @SerialName("status") val status: String? = null
)

@Serializable
data class HandlePaymentRequest(
    @SerialName("payment_channel_id") val paymentChannelId: String,
    @SerialName("event") val event: String = "payment_package",
    @SerialName("regional_package_id") val regionalPackageId: String? = null,
    @SerialName("customer_id") val customerId: String
)

@Serializable
data class HandlePaymentResponse(
    @SerialName("statusCode") val statusCode: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("data") val data: JsonElement? = null,
    @SerialName("result") val result: JsonElement? = null
)

@Serializable
data class CurrentPaymentRequest(
    @SerialName("customer_id") val customerId: String
)

@Serializable
data class VaDetail(
    @SerialName("va") val va: String? = null
)

@Serializable
data class PayloadAction(
    @SerialName("name") val name: String? = null,
    @SerialName("value") val value: String? = null
)

@Serializable
data class PaymentPayload(
    @SerialName("actions") val actions: List<PayloadAction> = emptyList()
)

@Serializable
data class CurrentPaymentResult(
    @SerialName("trx_code") val trxCode: String? = null,
    @SerialName("payment_method") val paymentMethod: String? = null,
    @SerialName("payment_status") val paymentStatus: String? = null,
    @SerialName("grand_total") val grandTotal: Double? = null,
    @SerialName("payment_number") val paymentNumber: String? = null,
    @SerialName("payment_code") val paymentCode: String? = null,
    @SerialName("customer_id") val customerIdRaw: JsonElement? = null,
    @SerialName("va") val va: VaDetail? = null,
    @SerialName("payment_payload") val paymentPayload: PaymentPayload? = null,
    // Batas waktu dari server/gateway. Nama field belum terkonfirmasi dari
    // respons transaksi asli, jadi semua kandidat wajar dibaca; yang pertama
    // terisi dipakai. JsonElement agar toleran string maupun angka epoch.
    @SerialName("expires_at") val expiresAt: JsonElement? = null,
    @SerialName("expiry_date") val expiryDate: JsonElement? = null,
    @SerialName("expired_at") val expiredAt: JsonElement? = null,
    @SerialName("payment_deadline") val paymentDeadline: JsonElement? = null,
    @SerialName("deadline") val deadline: JsonElement? = null,
    @SerialName("due_date") val dueDate: JsonElement? = null,
    @SerialName("expiry_time") val expiryTime: JsonElement? = null,
    @SerialName("expiration_date") val expirationDate: JsonElement? = null,
    @SerialName("valid_until") val validUntil: JsonElement? = null,
    @SerialName("expire_date") val expireDate: JsonElement? = null,
    @SerialName("expiry_at") val expiryAt: JsonElement? = null,
    @SerialName("payment_expiry") val paymentExpiry: JsonElement? = null,
    @SerialName("created_at") val createdAt: JsonElement? = null,
    @SerialName("created_date") val createdDate: JsonElement? = null,
    @SerialName("transaction_date") val transactionDate: JsonElement? = null,
    @SerialName("order_date") val orderDate: JsonElement? = null
) {
    private fun rawText(element: JsonElement?): String? {
        val primitive = element as? kotlinx.serialization.json.JsonPrimitive ?: return null
        return primitive.content.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    }

    /** Nilai mentah batas waktu pertama yang dikirim server, bila ada. */
    val expiryRaw: String?
        get() = listOf(
            expiresAt, expiryDate, expiredAt, paymentDeadline, deadline, dueDate,
            expiryTime, expirationDate, validUntil, expireDate, expiryAt, paymentExpiry
        ).firstNotNullOfOrNull { rawText(it) }

    /** Nilai mentah waktu transaksi dibuat pertama yang dikirim server, bila ada. */
    val createdRaw: String?
        get() = listOf(createdAt, createdDate, transactionDate, orderDate)
            .firstNotNullOfOrNull { rawText(it) }

    val customerIdString: String?
        get() {
            val raw = customerIdRaw
            return when {
                raw is kotlinx.serialization.json.JsonObject -> raw["id"]?.let { if (it is kotlinx.serialization.json.JsonPrimitive) it.content else null }
                raw is kotlinx.serialization.json.JsonPrimitive && raw.isString -> raw.content
                else -> null
            }
        }
}

@Serializable
data class CurrentPaymentResponse(
    @SerialName("statusCode") val statusCode: Int? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("result") val result: CurrentPaymentResult? = null,
    @SerialName("data") val data: CurrentPaymentResult? = null
) {
    val payment: CurrentPaymentResult?
        get() = result ?: data
}

@Serializable
data class CheckStatusRequest(
    @SerialName("trx_code") val trxCode: String,
    @SerialName("customer_id") val customerId: String
)

data class PaymentCheckStatusResult(
    val isSettled: Boolean,
    val paymentStatus: String? = null,
    val message: String? = null
)
