package com.example.rumattire

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

/*
|--------------------------------------------------------------------------
| KONFIGURASI API LARAVEL
|--------------------------------------------------------------------------
*/

internal object LaravelApiConfig {
    const val BASE_URL = "https://rumattire.sovereigns.my.id/api/"
    const val CONNECT_TIMEOUT_MS = 15000
    const val READ_TIMEOUT_MS = 15000
}

/*
|--------------------------------------------------------------------------
| MODEL RESPONS AUTENTIKASI (SESUAI SIGNATURE LocalAccounts.kt)
|--------------------------------------------------------------------------
*/

internal data class LaravelLoginResponse(
    val token: String,
    val userId: Long,
    val name: String,
    val email: String,
    val role: String
)

internal sealed interface LaravelSessionResult {
    data class Valid(
        val userId: Long,
        val name: String,
        val email: String,
        val role: String
    ) : LaravelSessionResult

    data object Unauthorized : LaravelSessionResult

    data class NetworkError(
        val message: String
    ) : LaravelSessionResult
}

internal sealed interface LaravelApiResult<out T> {
    data class Success<T>(val data: T, val message: String = "") : LaravelApiResult<T>
    data class Failure(val message: String, val code: Int = 0) : LaravelApiResult<Nothing>
}

/*
|--------------------------------------------------------------------------
| MODEL DATA CRUD LARAVEL API
|--------------------------------------------------------------------------
*/

internal data class RemoteCustomer(
    val id: Int,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val notes: String = ""
)

internal data class RemoteInventoryItem(
    val id: Int,
    val sku: String,
    val name: String,
    val category: String,
    val description: String,
    val quantityTotal: Int,
    val quantityAvailable: Int,
    val rentalPrice: Double,
    val conditionStatus: String
)

internal data class RemoteBoxLine(
    val boxItemId: Int,
    val boxId: Int,
    val inventoryItemId: Int,
    val sku: String,
    val name: String,
    val category: String,
    val quantity: Int,
    val quantityTotal: Int
)

internal data class RemoteBox(
    val id: Int,
    val boxCode: String,
    val qrCode: String,
    val label: String,
    val status: String,
    val notes: String,
    val contents: List<RemoteBoxLine>
)

internal data class RemoteOrderLine(
    val id: Int,
    val inventoryItemId: Int,
    val sku: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Double,
    val subtotal: Double
)

internal data class RemotePayment(
    val id: Int,
    val orderId: Int,
    val orderCode: String,
    val customerName: String,
    val amount: Double,
    val paymentType: String,
    val method: String,
    val status: String,
    val reference: String,
    val paidAt: String,
    val notes: String
)

internal data class RemoteOrder(
    val id: Int,
    val orderCode: String,
    val customerId: Int,
    val customerName: String,
    val customerPhone: String,
    val eventDate: String,
    val eventType: String,
    val eventLocation: String,
    val pickupAt: String,
    val returnDueAt: String,
    val totalAmount: Double,
    val status: String,
    val paymentStatus: String,
    val notes: String,
    val items: List<RemoteOrderLine>,
    val payments: List<RemotePayment>
)

internal data class RemoteChecklistDetail(
    val id: Int,
    val inventoryItemId: Int,
    val sku: String,
    val description: String,
    val expectedQuantity: Int,
    val checkedQuantity: Int,
    val isChecked: Boolean,
    val notes: String
)

internal data class RemoteChecklist(
    val id: Int,
    val orderId: Int,
    val orderCode: String,
    val customerName: String,
    val type: String,
    val status: String,
    val details: List<RemoteChecklistDetail>
)

/*
|--------------------------------------------------------------------------
| CLIENT HTTP UNTUK LARAVEL SANCTUM API
|--------------------------------------------------------------------------
*/

internal object LaravelApiClient {

    @Volatile
    var lastErrorMessage: String? = null
        private set

    private data class HttpResponse(
        val code: Int,
        val body: String
    )

    private fun normalizeEndpoint(endpoint: String): String {
        return endpoint.trimStart('/')
    }

    private fun extractListArray(dataNode: Any?): JSONArray {
        return when (dataNode) {
            is JSONArray -> dataNode
            is JSONObject -> dataNode.optJSONArray("data") ?: JSONArray()
            else -> JSONArray()
        }
    }

    private fun JSONObject.optCleanString(vararg keys: String): String {
        for (key in keys) {
            if (!has(key) || isNull(key)) continue
            val value = opt(key)
            if (value != null && value != JSONObject.NULL) {
                val str = value.toString().trim()
                if (str.isNotBlank() && !str.equals("null", ignoreCase = true)) {
                    return str
                }
            }
        }
        return ""
    }

    private fun JSONObject.optNestedObject(vararg keys: String): JSONObject? {
        for (key in keys) {
            val obj = optJSONObject(key)
            if (obj != null) return obj
        }
        return null
    }

    private fun JSONObject.optNestedArray(vararg keys: String): JSONArray {
        for (key in keys) {
            val arr = optJSONArray(key)
            if (arr != null) return arr
        }
        return JSONArray()
    }

    private fun parseValidationError(json: JSONObject?, fallback: String): String {
        if (json == null) return fallback
        val errorsObj = json.optJSONObject("errors")
        if (errorsObj != null) {
            val keys = errorsObj.keys()
            if (keys.hasNext()) {
                val firstKey = keys.next()
                val arr = errorsObj.optJSONArray(firstKey)
                val firstMsg = arr?.optString(0)?.takeIf { it.isNotBlank() }
                if (firstMsg != null) return firstMsg
            }
        }
        return json.optCleanString("message").ifBlank { fallback }
    }

    /*
    |--------------------------------------------------------------------------
    | AUTHENTICATION (KOMPATIBEL DENGAN LocalAccounts.kt)
    |--------------------------------------------------------------------------
    */

    fun login(
        email: String,
        password: String,
        deviceName: String = "Rum-Attire-Android"
    ): LaravelLoginResponse? {
        lastErrorMessage = null
        return try {
            val payload = JSONObject().apply {
                put("email", email)
                put("password", password)
                put("device_name", deviceName)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "login",
                payload = payload
            )

            val json = runCatching {
                JSONObject(response.body)
            }.getOrNull()

            if (
                response.code in 200..299 &&
                json?.optBoolean("success") == true
            ) {
                val token = json.optCleanString("token")
                val userObj = json.optNestedObject("user")

                if (token.isNotBlank() && userObj != null) {
                    val userId = userObj.optLong("id", 0L)
                    val name = userObj.optCleanString("name")
                    val userEmail = userObj.optCleanString("email").ifBlank { email }
                    val role = userObj.optCleanString("role")

                    if (name.isNotBlank() && role.isNotBlank()) {
                        LaravelLoginResponse(
                            token = token,
                            userId = userId,
                            name = name,
                            email = userEmail,
                            role = role
                        )
                    } else {
                        lastErrorMessage = "Data profil akun dari server tidak lengkap."
                        null
                    }
                } else {
                    lastErrorMessage = "Respons token dari server tidak lengkap."
                    null
                }
            } else {
                lastErrorMessage = parseValidationError(
                    json,
                    when (response.code) {
                        401 -> "Email atau kata sandi salah."
                        403 -> "Akun Anda sedang dinonaktifkan."
                        422 -> "Periksa kembali format email dan kata sandi."
                        else -> "Gagal masuk ke server (${response.code})."
                    }
                )
                null
            }
        } catch (_: Exception) {
            lastErrorMessage = "Tidak dapat terhubung ke server. Periksa koneksi internet."
            null
        }
    }

    fun registerEmployee(
        name: String,
        email: String,
        password: String
    ): Boolean {
        lastErrorMessage = null
        return try {
            val payload = JSONObject().apply {
                put("name", name)
                put("email", email)
                put("password", password)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "register",
                payload = payload
            )

            val json = runCatching {
                JSONObject(response.body)
            }.getOrNull()

            if (
                response.code in 200..299 &&
                json?.optBoolean("success") == true
            ) {
                true
            } else {
                lastErrorMessage = parseValidationError(
                    json,
                    "Pendaftaran gagal (${response.code})."
                )
                false
            }
        } catch (_: Exception) {
            lastErrorMessage = "Tidak dapat terhubung ke server."
            false
        }
    }

    fun fetchCurrentUser(authToken: String): LaravelSessionResult {
        return try {
            val response = requestJson(
                method = "GET",
                endpoint = "me",
                authToken = authToken
            )

            if (response.code == 401 || response.code == 403) {
                return LaravelSessionResult.Unauthorized
            }

            val json = runCatching {
                JSONObject(response.body)
            }.getOrNull()

            if (
                response.code in 200..299 &&
                json?.optBoolean("success") == true
            ) {
                val userObj = json.optNestedObject("user")
                if (userObj != null) {
                    val name = userObj.optCleanString("name")
                    val email = userObj.optCleanString("email")
                    val role = userObj.optCleanString("role")
                    if (name.isNotBlank() && email.isNotBlank() && role.isNotBlank()) {
                        LaravelSessionResult.Valid(
                            userId = userObj.optLong("id", 0L),
                            name = name,
                            email = email,
                            role = role
                        )
                    } else {
                        LaravelSessionResult.Unauthorized
                    }
                } else {
                    LaravelSessionResult.Unauthorized
                }
            } else {
                LaravelSessionResult.NetworkError(
                    "Gagal memverifikasi sesi (${response.code})."
                )
            }
        } catch (_: Exception) {
            LaravelSessionResult.NetworkError(
                "Koneksi ke server terputus."
            )
        }
    }

    fun logout(authToken: String): Boolean {
        return try {
            val response = requestJson(
                method = "POST",
                endpoint = "logout",
                authToken = authToken
            )
            response.code in 200..299 || response.code == 401
        } catch (_: Exception) {
            false
        }
    }

    fun changePassword(
        authToken: String,
        currentPassword: String,
        newPassword: String
    ): Pair<Boolean, String> {
        return try {
            val payload = JSONObject().apply {
                put("current_password", currentPassword)
                put("password", newPassword)
                put("password_confirmation", newPassword)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "change-password",
                payload = payload,
                authToken = authToken
            )

            val json = runCatching {
                JSONObject(response.body)
            }.getOrNull()

            if (
                response.code in 200..299 &&
                json?.optBoolean("success") == true
            ) {
                val message = json.optCleanString("message")
                    .ifBlank { "Kata sandi berhasil diperbarui." }
                true to message
            } else {
                val message = parseValidationError(
                    json,
                    "Gagal mengubah kata sandi (${response.code})."
                )
                false to message
            }
        } catch (_: Exception) {
            false to "Tidak dapat terhubung ke server."
        }
    }

    fun registerDeviceFid(
        authToken: String,
        installationId: String
    ): Boolean {
        return try {
            val payload = JSONObject().apply {
                put("firebase_installation_id", installationId)
                put("platform", "android")
            }

            val response = requestJson(
                method = "POST",
                endpoint = "devices/fid",
                payload = payload,
                authToken = authToken
            )

            response.code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    fun unregisterDeviceFid(
        authToken: String,
        installationId: String
    ): Boolean {
        return try {
            val payload = JSONObject().apply {
                put("firebase_installation_id", installationId)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "devices/fid/unregister",
                payload = payload,
                authToken = authToken
            )

            response.code in 200..299 || response.code == 404 || response.code == 405
        } catch (_: Exception) {
            false
        }
    }

    /*
    |--------------------------------------------------------------------------
    | INVENTORY CRUD (/api/inventory)
    |--------------------------------------------------------------------------
    */

    fun fetchInventory(
        authToken: String,
        search: String? = null,
        category: String? = null,
        perPage: Int = 100
    ): LaravelApiResult<List<RemoteInventoryItem>> {
        return try {
            val params = mutableListOf("per_page=$perPage")
            if (!search.isNullOrBlank()) {
                params.add("search=${URLEncoder.encode(search, "UTF-8")}")
            }
            if (!category.isNullOrBlank() && category != "Semua") {
                params.add("category=${URLEncoder.encode(category, "UTF-8")}")
            }

            val response = requestJson(
                method = "GET",
                endpoint = "inventory?${params.joinToString("&")}",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val array = extractListArray(json.opt("data"))
                val items = buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(parseInventoryItem(it)) }
                    }
                }
                LaravelApiResult.Success(items, json.optCleanString("message"))
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat inventori (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat inventori.")
        }
    }

    fun createInventoryItem(
        authToken: String,
        sku: String,
        name: String,
        category: String?,
        description: String?,
        quantityTotal: Int,
        quantityAvailable: Int = quantityTotal,
        rentalPrice: Double,
        conditionStatus: String = "good"
    ): LaravelApiResult<RemoteInventoryItem> {
        return try {
            val payload = JSONObject().apply {
                put("sku", sku)
                put("name", name)
                if (!category.isNullOrBlank()) put("category", category)
                if (!description.isNullOrBlank()) put("description", description)
                put("quantity_total", quantityTotal)
                put("quantity_available", quantityAvailable)
                put("rental_price", rentalPrice)
                put("condition_status", conditionStatus)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "inventory",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Respons data inventori kosong.")
                LaravelApiResult.Success(
                    parseInventoryItem(dataObj),
                    json.optCleanString("message").ifBlank { "Inventaris berhasil ditambahkan." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menambah inventori (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun updateInventoryItem(
        authToken: String,
        id: Int,
        sku: String? = null,
        name: String? = null,
        category: String? = null,
        description: String? = null,
        quantityTotal: Int? = null,
        quantityAvailable: Int? = null,
        rentalPrice: Double? = null,
        conditionStatus: String? = null
    ): LaravelApiResult<RemoteInventoryItem> {
        return try {
            val payload = JSONObject().apply {
                if (sku != null) put("sku", sku)
                if (name != null) put("name", name)
                if (category != null) put("category", category)
                if (description != null) put("description", description)
                if (quantityTotal != null) put("quantity_total", quantityTotal)
                if (quantityAvailable != null) put("quantity_available", quantityAvailable)
                if (rentalPrice != null) put("rental_price", rentalPrice)
                if (conditionStatus != null) put("condition_status", conditionStatus)
            }

            val response = requestJson(
                method = "PUT",
                endpoint = "inventory/$id",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Respons data inventori kosong.")
                LaravelApiResult.Success(
                    parseInventoryItem(dataObj),
                    json.optCleanString("message").ifBlank { "Inventaris berhasil diperbarui." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memperbarui inventori (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun deleteInventoryItem(
        authToken: String,
        id: Int
    ): LaravelApiResult<Unit> {
        return try {
            val response = requestJson(
                method = "DELETE",
                endpoint = "inventory/$id",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                LaravelApiResult.Success(
                    Unit,
                    json.optCleanString("message").ifBlank { "Inventaris berhasil dihapus." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menghapus inventori (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    /*
    |--------------------------------------------------------------------------
    | BOX & BOX CONTENT CRUD (/api/boxes)
    |--------------------------------------------------------------------------
    */

    fun fetchBoxes(
        authToken: String,
        search: String? = null,
        status: String? = null,
        perPage: Int = 100
    ): LaravelApiResult<List<RemoteBox>> {
        return try {
            val params = mutableListOf("per_page=$perPage")
            if (!search.isNullOrBlank()) {
                params.add("search=${URLEncoder.encode(search, "UTF-8")}")
            }
            if (!status.isNullOrBlank()) {
                params.add("status=${URLEncoder.encode(status, "UTF-8")}")
            }

            val response = requestJson(
                method = "GET",
                endpoint = "boxes?${params.joinToString("&")}",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val array = extractListArray(json.opt("data"))
                val boxes = buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(parseBox(it)) }
                    }
                }
                LaravelApiResult.Success(boxes)
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat data box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat box.")
        }
    }

    fun fetchBoxDetail(
        authToken: String,
        boxId: Int
    ): LaravelApiResult<RemoteBox> {
        return try {
            val response = requestJson(
                method = "GET",
                endpoint = "boxes/$boxId",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data box kosong.")
                LaravelApiResult.Success(parseBox(dataObj))
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat detail box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat detail box.")
        }
    }

    fun scanBoxByQr(
        authToken: String,
        qrCode: String
    ): LaravelApiResult<RemoteBox> {
        return try {
            val payload = JSONObject().apply {
                put("qr_code", qrCode.trim())
            }
            val response = requestJson(
                method = "POST",
                endpoint = "boxes/scan",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data box tidak ditemukan.")
                LaravelApiResult.Success(
                    parseBox(dataObj),
                    json.optCleanString("message").ifBlank { "Data Box berhasil ditemukan." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "QR Code Box tidak ditemukan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memindai QR box.")
        }
    }

    fun createBox(
        authToken: String,
        boxCode: String,
        label: String?,
        notes: String?,
        status: String = "active",
        items: List<Pair<Int, Int>> = emptyList()
    ): LaravelApiResult<RemoteBox> {
        return try {
            val payload = JSONObject().apply {
                put("box_code", boxCode)
                if (!label.isNullOrBlank()) put("label", label)
                if (!notes.isNullOrBlank()) put("notes", notes)
                put("status", status)
                if (items.isNotEmpty()) {
                    val arr = JSONArray()
                    items.forEach { (invId, qty) ->
                        arr.put(JSONObject().apply {
                            put("inventory_item_id", invId)
                            put("quantity", qty)
                        })
                    }
                    put("items", arr)
                }
            }

            val response = requestJson(
                method = "POST",
                endpoint = "boxes",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Respons data box kosong.")
                LaravelApiResult.Success(
                    parseBox(dataObj),
                    json.optCleanString("message").ifBlank { "Box berhasil dibuat." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal membuat box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun updateBox(
        authToken: String,
        boxId: Int,
        boxCode: String? = null,
        label: String? = null,
        notes: String? = null,
        status: String? = null
    ): LaravelApiResult<RemoteBox> {
        return try {
            val payload = JSONObject().apply {
                if (boxCode != null) put("box_code", boxCode)
                if (label != null) put("label", label)
                if (notes != null) put("notes", notes)
                if (status != null) put("status", status)
            }

            val response = requestJson(
                method = "PUT",
                endpoint = "boxes/$boxId",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Respons data box kosong.")
                LaravelApiResult.Success(
                    parseBox(dataObj),
                    json.optCleanString("message").ifBlank { "Informasi Box berhasil diperbarui." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memperbarui box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun deleteBox(
        authToken: String,
        boxId: Int
    ): LaravelApiResult<Unit> {
        return try {
            val response = requestJson(
                method = "DELETE",
                endpoint = "boxes/$boxId",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                LaravelApiResult.Success(
                    Unit,
                    json.optCleanString("message").ifBlank { "Box berhasil dihapus." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menghapus box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun addItemToBox(
        authToken: String,
        boxId: Int,
        inventoryItemId: Int,
        quantity: Int
    ): LaravelApiResult<RemoteBoxLine> {
        return try {
            val payload = JSONObject().apply {
                put("inventory_item_id", inventoryItemId)
                put("quantity", quantity)
            }
            val response = requestJson(
                method = "POST",
                endpoint = "boxes/$boxId/items",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data item box kosong.")
                LaravelApiResult.Success(
                    parseBoxLine(dataObj, boxId),
                    json.optCleanString("message").ifBlank { "Barang berhasil ditambahkan ke Box." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menambahkan barang ke box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun updateBoxItemQuantity(
        authToken: String,
        boxId: Int,
        boxItemId: Int,
        quantity: Int
    ): LaravelApiResult<RemoteBoxLine> {
        return try {
            val payload = JSONObject().apply {
                put("quantity", quantity)
            }
            val response = requestJson(
                method = "PUT",
                endpoint = "boxes/$boxId/items/$boxItemId",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data item box kosong.")
                LaravelApiResult.Success(
                    parseBoxLine(dataObj, boxId),
                    json.optCleanString("message").ifBlank { "Jumlah barang di dalam Box berhasil diperbarui." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal mengubah jumlah barang di box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun removeItemFromBox(
        authToken: String,
        boxId: Int,
        boxItemId: Int
    ): LaravelApiResult<Unit> {
        return try {
            val response = requestJson(
                method = "DELETE",
                endpoint = "boxes/$boxId/items/$boxItemId",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                LaravelApiResult.Success(
                    Unit,
                    json.optCleanString("message").ifBlank { "Barang berhasil dikeluarkan dari Box." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal mengeluarkan barang dari box (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    /*
    |--------------------------------------------------------------------------
    | CUSTOMERS CRUD (/api/customers)
    |--------------------------------------------------------------------------
    */

    fun fetchCustomers(
        authToken: String,
        search: String? = null,
        perPage: Int = 100
    ): LaravelApiResult<List<RemoteCustomer>> {
        return try {
            val params = mutableListOf("per_page=$perPage")
            if (!search.isNullOrBlank()) {
                params.add("search=${URLEncoder.encode(search, "UTF-8")}")
            }
            val response = requestJson(
                method = "GET",
                endpoint = "customers?${params.joinToString("&")}",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val array = extractListArray(json.opt("data"))
                val list = buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(parseCustomer(it)) }
                    }
                }
                LaravelApiResult.Success(list)
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat pelanggan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun createCustomer(
        authToken: String,
        name: String,
        phone: String? = null,
        address: String? = null,
        notes: String? = null
    ): LaravelApiResult<RemoteCustomer> {
        return try {
            val payload = JSONObject().apply {
                put("name", name.trim())
                if (!phone.isNullOrBlank()) put("phone", phone.trim())
                if (!address.isNullOrBlank()) put("address", address.trim())
                if (!notes.isNullOrBlank()) put("notes", notes.trim())
            }
            val response = requestJson(
                method = "POST",
                endpoint = "customers",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data pelanggan kosong.")
                LaravelApiResult.Success(
                    parseCustomer(dataObj),
                    json.optCleanString("message").ifBlank { "Pelanggan berhasil ditambahkan." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menambah pelanggan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun resolveOrCreateCustomer(
        authToken: String,
        customerName: String,
        phone: String? = null
    ): LaravelApiResult<RemoteCustomer> {
        val cleanName = customerName.trim()
        if (cleanName.isBlank()) {
            return LaravelApiResult.Failure("Nama pelanggan tidak boleh kosong.")
        }

        val searchRes = fetchCustomers(authToken = authToken, search = cleanName, perPage = 20)
        if (searchRes is LaravelApiResult.Success) {
            val exact = searchRes.data.firstOrNull {
                it.name.equals(cleanName, ignoreCase = true)
            }
            if (exact != null) {
                return LaravelApiResult.Success(exact)
            }
        }

        return createCustomer(
            authToken = authToken,
            name = cleanName,
            phone = phone
        )
    }

    /*
    |--------------------------------------------------------------------------
    | ORDERS CRUD (/api/orders)
    |--------------------------------------------------------------------------
    */

    fun fetchOrders(
        authToken: String,
        status: String? = null,
        search: String? = null,
        perPage: Int = 100
    ): LaravelApiResult<List<RemoteOrder>> {
        return try {
            val params = mutableListOf("per_page=$perPage")
            if (!status.isNullOrBlank()) {
                params.add("status=${URLEncoder.encode(status, "UTF-8")}")
            }
            if (!search.isNullOrBlank()) {
                params.add("search=${URLEncoder.encode(search, "UTF-8")}")
            }

            val response = requestJson(
                method = "GET",
                endpoint = "orders?${params.joinToString("&")}",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val array = extractListArray(json.opt("data"))
                val list = buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(parseOrder(it)) }
                    }
                }
                LaravelApiResult.Success(list)
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat pesanan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat pesanan.")
        }
    }

    fun fetchOrderDetail(
        authToken: String,
        orderId: Int
    ): LaravelApiResult<RemoteOrder> {
        return try {
            val response = requestJson(
                method = "GET",
                endpoint = "orders/$orderId",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data pesanan kosong.")
                LaravelApiResult.Success(parseOrder(dataObj))
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat detail pesanan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat detail pesanan.")
        }
    }

    fun createOrder(
        authToken: String,
        customerId: Int,
        eventDate: String,
        eventType: String?,
        eventLocation: String?,
        pickupAt: String?,
        returnDueAt: String?,
        notes: String?,
        items: List<Triple<Int, Int, Double?>>
    ): LaravelApiResult<RemoteOrder> {
        return try {
            val payload = JSONObject().apply {
                put("customer_id", customerId)
                put("event_date", eventDate)
                if (!eventType.isNullOrBlank()) put("event_type", eventType)
                if (!eventLocation.isNullOrBlank()) put("event_location", eventLocation)
                if (!pickupAt.isNullOrBlank()) put("pickup_at", pickupAt)
                if (!returnDueAt.isNullOrBlank()) put("return_due_at", returnDueAt)
                if (!notes.isNullOrBlank()) put("notes", notes)

                val arr = JSONArray()
                items.forEach { (invId, qty, unitPrice) ->
                    arr.put(JSONObject().apply {
                        put("inventory_item_id", invId)
                        put("quantity", qty)
                        if (unitPrice != null) put("unit_price", unitPrice)
                    })
                }
                put("items", arr)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "orders",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Respons data pesanan kosong.")
                LaravelApiResult.Success(
                    parseOrder(dataObj),
                    json.optCleanString("message").ifBlank { "Pesanan berhasil dibuat." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal membuat pesanan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun updateOrder(
        authToken: String,
        orderId: Int,
        customerId: Int? = null,
        eventDate: String? = null,
        eventType: String? = null,
        eventLocation: String? = null,
        pickupAt: String? = null,
        returnDueAt: String? = null,
        notes: String? = null,
        status: String? = null,
        items: List<Triple<Int, Int, Double?>>? = null
    ): LaravelApiResult<RemoteOrder> {
        return try {
            val payload = JSONObject().apply {
                if (customerId != null) put("customer_id", customerId)
                if (eventDate != null) put("event_date", eventDate)
                if (eventType != null) put("event_type", eventType)
                if (eventLocation != null) put("event_location", eventLocation)
                if (pickupAt != null) put("pickup_at", pickupAt)
                if (returnDueAt != null) put("return_due_at", returnDueAt)
                if (notes != null) put("notes", notes)
                if (status != null) put("status", status)
                if (items != null) {
                    val arr = JSONArray()
                    items.forEach { (invId, qty, unitPrice) ->
                        arr.put(JSONObject().apply {
                            put("inventory_item_id", invId)
                            put("quantity", qty)
                            if (unitPrice != null) put("unit_price", unitPrice)
                        })
                    }
                    put("items", arr)
                }
            }

            val response = requestJson(
                method = "PUT",
                endpoint = "orders/$orderId",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Respons data pesanan kosong.")
                LaravelApiResult.Success(
                    parseOrder(dataObj),
                    json.optCleanString("message").ifBlank { "Pesanan berhasil diperbarui." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memperbarui pesanan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun deleteOrder(
        authToken: String,
        orderId: Int
    ): LaravelApiResult<Unit> {
        return try {
            val response = requestJson(
                method = "DELETE",
                endpoint = "orders/$orderId",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                LaravelApiResult.Success(
                    Unit,
                    json.optCleanString("message").ifBlank { "Pesanan berhasil dihapus." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menghapus pesanan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    /*
    |--------------------------------------------------------------------------
    | PAYMENTS CRUD (/api/payments)
    |--------------------------------------------------------------------------
    */

    fun fetchPayments(
        authToken: String,
        orderId: Int? = null,
        perPage: Int = 100
    ): LaravelApiResult<List<RemotePayment>> {
        return try {
            val params = mutableListOf("per_page=$perPage")
            if (orderId != null) {
                params.add("order_id=$orderId")
            }
            val response = requestJson(
                method = "GET",
                endpoint = "payments?${params.joinToString("&")}",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val array = extractListArray(json.opt("data"))
                val list = buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(parsePayment(it)) }
                    }
                }
                LaravelApiResult.Success(list)
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat pembayaran (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat pembayaran.")
        }
    }

    fun createPayment(
        authToken: String,
        orderId: Int,
        amount: Double,
        paymentType: String,
        method: String?,
        status: String = "paid",
        reference: String? = null,
        notes: String? = null
    ): LaravelApiResult<RemotePayment> {
        return try {
            val payload = JSONObject().apply {
                put("order_id", orderId)
                put("amount", amount)
                put("payment_type", paymentType)
                if (!method.isNullOrBlank()) put("method", method)
                put("status", status)
                if (!reference.isNullOrBlank()) put("reference", reference)
                if (!notes.isNullOrBlank()) put("notes", notes)
            }

            val response = requestJson(
                method = "POST",
                endpoint = "payments",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data pembayaran kosong.")
                LaravelApiResult.Success(
                    parsePayment(dataObj),
                    json.optCleanString("message").ifBlank { "Pembayaran berhasil dicatat." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal mencatat pembayaran (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    fun updatePaymentStatus(
        authToken: String,
        paymentId: Int,
        status: String
    ): LaravelApiResult<RemotePayment> {
        return try {
            val payload = JSONObject().apply {
                put("status", status)
            }
            val response = requestJson(
                method = "PATCH",
                endpoint = "payments/$paymentId/status",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data pembayaran kosong.")
                LaravelApiResult.Success(
                    parsePayment(dataObj),
                    json.optCleanString("message").ifBlank { "Status pembayaran berhasil diperbarui." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal mengubah status pembayaran (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Tidak dapat terhubung ke server.")
        }
    }

    /*
    |--------------------------------------------------------------------------
    | CHECKLISTS CRUD (/api/checklists & /api/orders/{order}/checklists)
    |--------------------------------------------------------------------------
    */

    fun fetchChecklists(
        authToken: String,
        orderId: Int? = null,
        type: String? = null,
        perPage: Int = 50
    ): LaravelApiResult<List<RemoteChecklist>> {
        return try {
            val params = mutableListOf("per_page=$perPage")
            if (orderId != null) params.add("order_id=$orderId")
            if (!type.isNullOrBlank()) params.add("type=${URLEncoder.encode(type, "UTF-8")}")

            val response = requestJson(
                method = "GET",
                endpoint = "checklists?${params.joinToString("&")}",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val array = extractListArray(json.opt("data"))
                val list = buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(parseChecklist(it)) }
                    }
                }
                LaravelApiResult.Success(list)
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memuat checklist (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memuat checklist.")
        }
    }

    fun getOrCreateOrderChecklist(
        authToken: String,
        orderId: Int,
        type: String
    ): LaravelApiResult<RemoteChecklist> {
        return try {
            val existingResp = requestJson(
                method = "GET",
                endpoint = "orders/$orderId/checklists",
                authToken = authToken
            )
            val existingJson = runCatching { JSONObject(existingResp.body) }.getOrNull()
            if (existingResp.code in 200..299 && existingJson?.optBoolean("success") == true) {
                val arr = extractListArray(existingJson.opt("data"))
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i) ?: continue
                    if (itemObj.optCleanString("type").equals(type, ignoreCase = true)) {
                        return LaravelApiResult.Success(parseChecklist(itemObj))
                    }
                }
            }

            val payload = JSONObject().apply {
                put("type", type)
            }
            val createResp = requestJson(
                method = "POST",
                endpoint = "orders/$orderId/checklists",
                payload = payload,
                authToken = authToken
            )
            val createJson = runCatching { JSONObject(createResp.body) }.getOrNull()
            if (createResp.code in 200..299 && createJson?.optBoolean("success") == true) {
                val dataObj = createJson.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data checklist kosong.")
                LaravelApiResult.Success(
                    parseChecklist(dataObj),
                    createJson.optCleanString("message").ifBlank { "Checklist berhasil dibuat." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(createJson, "Gagal membuat checklist (${createResp.code})."),
                    createResp.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memproses checklist.")
        }
    }

    fun updateChecklistDetail(
        authToken: String,
        checklistId: Int,
        detailId: Int,
        checkedQuantity: Int? = null,
        isChecked: Boolean? = null,
        notes: String? = null
    ): LaravelApiResult<RemoteChecklistDetail> {
        return try {
            val payload = JSONObject().apply {
                if (checkedQuantity != null) put("checked_quantity", checkedQuantity)
                if (isChecked != null) put("is_checked", isChecked)
                if (notes != null) put("notes", notes)
            }
            val response = requestJson(
                method = "PATCH",
                endpoint = "checklists/$checklistId/details/$detailId",
                payload = payload,
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data detail checklist kosong.")
                LaravelApiResult.Success(
                    parseChecklistDetail(dataObj),
                    json.optCleanString("message")
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal memperbarui pemeriksaan (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat memperbarui checklist.")
        }
    }

    fun completeChecklist(
        authToken: String,
        checklistId: Int
    ): LaravelApiResult<RemoteChecklist> {
        return try {
            val response = requestJson(
                method = "POST",
                endpoint = "checklists/$checklistId/complete",
                authToken = authToken
            )
            val json = runCatching { JSONObject(response.body) }.getOrNull()

            if (response.code in 200..299 && json?.optBoolean("success") == true) {
                val dataObj = json.optNestedObject("data")
                    ?: return LaravelApiResult.Failure("Data checklist kosong.")
                LaravelApiResult.Success(
                    parseChecklist(dataObj),
                    json.optCleanString("message").ifBlank { "Checklist berhasil diselesaikan." }
                )
            } else {
                LaravelApiResult.Failure(
                    parseValidationError(json, "Gagal menyelesaikan checklist (${response.code})."),
                    response.code
                )
            }
        } catch (_: Exception) {
            LaravelApiResult.Failure("Koneksi gagal saat menyelesaikan checklist.")
        }
    }

    /*
    |--------------------------------------------------------------------------
    | HTTP JSON HELPER
    |--------------------------------------------------------------------------
    */

    private fun requestJson(
        method: String,
        endpoint: String,
        payload: JSONObject? = null,
        authToken: String? = null
    ): HttpResponse {
        val url = URL(
            LaravelApiConfig.BASE_URL +
                    normalizeEndpoint(endpoint)
        )

        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = LaravelApiConfig.CONNECT_TIMEOUT_MS
            readTimeout = LaravelApiConfig.READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")

            if (!authToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $authToken")
            }

            if (payload != null) {
                doOutput = true
            }
        }

        return try {
            if (payload != null) {
                connection.outputStream.use { output ->
                    output.write(
                        payload.toString()
                            .toByteArray(StandardCharsets.UTF_8)
                    )
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val body = stream?.use { input ->
                BufferedReader(
                    InputStreamReader(input, StandardCharsets.UTF_8)
                ).readText()
            }.orEmpty()

            HttpResponse(code = code, body = body)
        } finally {
            connection.disconnect()
        }
    }

    /*
    |--------------------------------------------------------------------------
    | PARSER JSON -> MODEL
    |--------------------------------------------------------------------------
    */

    private fun parseCustomer(obj: JSONObject): RemoteCustomer {
        return RemoteCustomer(
            id = obj.optInt("id"),
            name = obj.optCleanString("name").ifBlank { "Pelanggan" },
            phone = obj.optCleanString("phone"),
            address = obj.optCleanString("address"),
            notes = obj.optCleanString("notes")
        )
    }

    private fun parseInventoryItem(obj: JSONObject): RemoteInventoryItem {
        val invId = obj.optInt("id")
        return RemoteInventoryItem(
            id = invId,
            sku = obj.optCleanString("sku", "item_sku", "code").ifBlank { "SKU-$invId" },
            name = obj.optCleanString("name", "item_name").ifBlank { "Barang" },
            category = obj.optCleanString("category").ifBlank { "Gaun" },
            description = obj.optCleanString("description", "notes"),
            quantityTotal = obj.optInt("quantity_total", obj.optInt("stock", 0)),
            quantityAvailable = obj.optInt(
                "quantity_available",
                obj.optInt("quantity_total", obj.optInt("stock", 0))
            ),
            rentalPrice = obj.optDouble("rental_price", obj.optDouble("price", 0.0)),
            conditionStatus = obj.optCleanString("condition_status").ifBlank { "good" }
        )
    }

    private fun parseBoxLine(obj: JSONObject, fallbackBoxId: Int): RemoteBoxLine {
        val inv = obj.optNestedObject("inventory_item", "inventoryItem", "item")
        val invId = obj.optInt("inventory_item_id", inv?.optInt("id") ?: 0)
        return RemoteBoxLine(
            boxItemId = obj.optInt("id"),
            boxId = obj.optInt("box_id", fallbackBoxId),
            inventoryItemId = invId,
            sku = obj.optCleanString("sku", "item_sku")
                .ifBlank { inv?.optCleanString("sku").orEmpty() }
                .ifBlank { "SKU-$invId" },
            name = obj.optCleanString("name", "item_name")
                .ifBlank { inv?.optCleanString("name").orEmpty() }
                .ifBlank { "Barang #$invId" },
            category = inv?.optCleanString("category").orEmpty().ifBlank { "Gaun" },
            quantity = obj.optInt("quantity", 1),
            quantityTotal = inv?.optInt("quantity_total", 1) ?: 1
        )
    }

    private fun parseBox(obj: JSONObject): RemoteBox {
        val boxId = obj.optInt("id")
        val contentsArr = obj.optNestedArray("contents", "box_items", "boxItems", "items")
        val lines = buildList {
            for (i in 0 until contentsArr.length()) {
                contentsArr.optJSONObject(i)?.let { add(parseBoxLine(it, boxId)) }
            }
        }
        val boxCode = obj.optCleanString("box_code", "code").ifBlank { "BOX-$boxId" }
        return RemoteBox(
            id = boxId,
            boxCode = boxCode,
            qrCode = obj.optCleanString("qr_code", "qr").ifBlank { boxCode },
            label = obj.optCleanString("label", "location").ifBlank { "Rak Penyimpanan" },
            status = obj.optCleanString("status").ifBlank { "active" },
            notes = obj.optCleanString("notes", "name"),
            contents = lines
        )
    }

    private fun parseOrderLine(obj: JSONObject): RemoteOrderLine {
        val inv = obj.optNestedObject("inventory_item", "inventoryItem", "item")
        val invId = obj.optInt("inventory_item_id", inv?.optInt("id") ?: 0)
        val sku = obj.optCleanString("sku", "item_sku")
            .ifBlank { inv?.optCleanString("sku").orEmpty() }
            .ifBlank { "SKU-$invId" }
        val name = obj.optCleanString("item_name_snapshot", "name", "description")
            .ifBlank { inv?.optCleanString("name").orEmpty() }
            .ifBlank { "Barang #$invId" }
        val qty = obj.optInt("quantity", 1)
        val unitPrice = obj.optDouble("unit_price", obj.optDouble("price", 0.0))
        return RemoteOrderLine(
            id = obj.optInt("id"),
            inventoryItemId = invId,
            sku = sku,
            name = name,
            quantity = qty,
            unitPrice = unitPrice,
            subtotal = obj.optDouble("subtotal", qty * unitPrice)
        )
    }

    private fun parsePayment(obj: JSONObject): RemotePayment {
        val orderObj = obj.optNestedObject("order")
        val custObj = orderObj?.optNestedObject("customer") ?: obj.optNestedObject("customer")
        return RemotePayment(
            id = obj.optInt("id"),
            orderId = obj.optInt("order_id", orderObj?.optInt("id") ?: 0),
            orderCode = obj.optCleanString("order_code")
                .ifBlank { orderObj?.optCleanString("order_code", "code").orEmpty() },
            customerName = obj.optCleanString("customer_name")
                .ifBlank { custObj?.optCleanString("name").orEmpty() }
                .ifBlank { "Pelanggan" },
            amount = obj.optDouble("amount", 0.0),
            paymentType = obj.optCleanString("payment_type", "type").ifBlank { "dp" },
            method = obj.optCleanString("method", "payment_method").ifBlank { "Transfer Bank" },
            status = obj.optCleanString("status").ifBlank { "paid" },
            reference = obj.optCleanString("reference"),
            paidAt = obj.optCleanString("paid_at", "created_at"),
            notes = obj.optCleanString("notes")
        )
    }

    private fun parseOrder(obj: JSONObject): RemoteOrder {
        val orderId = obj.optInt("id")
        val custObj = obj.optNestedObject("customer")
        val itemsArr = obj.optNestedArray("items", "order_items", "orderItems", "details")
        val paymentsArr = obj.optNestedArray("payments")

        val items = buildList {
            for (i in 0 until itemsArr.length()) {
                itemsArr.optJSONObject(i)?.let { add(parseOrderLine(it)) }
            }
        }
        val payments = buildList {
            for (i in 0 until paymentsArr.length()) {
                paymentsArr.optJSONObject(i)?.let { add(parsePayment(it)) }
            }
        }

        return RemoteOrder(
            id = orderId,
            orderCode = obj.optCleanString("order_code", "code").ifBlank { "ORD-$orderId" },
            customerId = obj.optInt("customer_id", custObj?.optInt("id") ?: 0),
            customerName = obj.optCleanString("customer_name")
                .ifBlank { custObj?.optCleanString("name").orEmpty() }
                .ifBlank { "Pelanggan" },
            customerPhone = obj.optCleanString("customer_phone")
                .ifBlank { custObj?.optCleanString("phone").orEmpty() },
            eventDate = obj.optCleanString("event_date"),
            eventType = obj.optCleanString("event_type", "package_name").ifBlank { "Paket Akad & Resepsi" },
            eventLocation = obj.optCleanString("event_location"),
            pickupAt = obj.optCleanString("pickup_at", "pickup_date"),
            returnDueAt = obj.optCleanString("return_due_at", "return_date"),
            totalAmount = obj.optDouble("total_amount", obj.optDouble("total", 0.0)),
            status = obj.optCleanString("status").ifBlank { "draft" },
            paymentStatus = obj.optCleanString("payment_status").ifBlank { "unpaid" },
            notes = obj.optCleanString("notes"),
            items = items,
            payments = payments
        )
    }

    private fun parseChecklistDetail(obj: JSONObject): RemoteChecklistDetail {
        val inv = obj.optNestedObject("inventory_item", "inventoryItem", "item")
        val invId = obj.optInt("inventory_item_id", inv?.optInt("id") ?: 0)
        val sku = obj.optCleanString("sku", "item_sku")
            .ifBlank { inv?.optCleanString("sku").orEmpty() }
            .ifBlank { "SKU-$invId" }
        val desc = obj.optCleanString("description", "name", "item_name")
            .ifBlank { inv?.optCleanString("name").orEmpty() }
            .ifBlank { "Barang #$invId" }
        val expectedQty = obj.optInt("expected_quantity", obj.optInt("quantity", 1))
        val checkedQty = obj.optInt("checked_quantity", 0)
        val checked = obj.has("is_checked") && !obj.isNull("is_checked") &&
                (obj.opt("is_checked") == true || obj.optInt("is_checked", 0) == 1)

        return RemoteChecklistDetail(
            id = obj.optInt("id"),
            inventoryItemId = invId,
            sku = sku,
            description = desc,
            expectedQuantity = expectedQty,
            checkedQuantity = checkedQty,
            isChecked = checked,
            notes = obj.optCleanString("notes")
        )
    }

    private fun parseChecklist(obj: JSONObject): RemoteChecklist {
        val checklistId = obj.optInt("id")
        val orderObj = obj.optNestedObject("order")
        val custObj = orderObj?.optNestedObject("customer") ?: obj.optNestedObject("customer")
        val detailsArr = obj.optNestedArray("details", "items", "checklist_details")
        val details = buildList {
            for (i in 0 until detailsArr.length()) {
                detailsArr.optJSONObject(i)?.let { add(parseChecklistDetail(it)) }
            }
        }
        return RemoteChecklist(
            id = checklistId,
            orderId = obj.optInt("order_id", orderObj?.optInt("id") ?: 0),
            orderCode = obj.optCleanString("order_code")
                .ifBlank { orderObj?.optCleanString("order_code", "code").orEmpty() },
            customerName = obj.optCleanString("customer_name")
                .ifBlank { custObj?.optCleanString("name").orEmpty() }
                .ifBlank { "Pelanggan" },
            type = obj.optCleanString("type").ifBlank { "preparation" },
            status = obj.optCleanString("status").ifBlank { "in_progress" },
            details = details
        )
    }
}

/*
|--------------------------------------------------------------------------
| HELPER KONVERSI TANGGAL & RUPIAH LARAVEL <-> ANDROID UI
|--------------------------------------------------------------------------
*/

internal fun formatRupiah(amount: Double): String {
    val nf = NumberFormat.getInstance(Locale("in", "ID")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    return "Rp ${nf.format(amount.toLong())}"
}

internal fun parseRupiahInput(text: String): Double {
    val digits = text.filter { it.isDigit() }
    return digits.toDoubleOrNull() ?: 0.0
}

internal fun parseLaravelIsoToMillis(raw: String?): Long {
    if (raw.isNullOrBlank()) return System.currentTimeMillis()
    val cleaned = raw.trim()
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd"
    )
    for (pattern in patterns) {
        try {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                if (pattern.endsWith("'Z'")) {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
            }
            val parsed = sdf.parse(cleaned)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
        }
    }
    return System.currentTimeMillis()
}

internal fun formatMillisToLaravelDate(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(millis))
}

internal fun formatMillisToLaravelDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    return sdf.format(Date(millis))
}

internal fun mapLaravelOrderStatusToUi(status: String): String {
    return when (status.lowercase(Locale.ROOT)) {
        "draft" -> "Menunggu konfirmasi"
        "confirmed" -> "Dikonfirmasi"
        "preparing" -> "Disiapkan"
        "ready" -> "Siap diambil"
        "ongoing" -> "Disewa"
        "completed" -> "Selesai"
        "cancelled" -> "Dibatalkan"
        else -> "Menunggu konfirmasi"
    }
}

internal fun mapUiOrderStatusToLaravel(status: String): String {
    return when (status.lowercase(Locale.ROOT)) {
        "menunggu konfirmasi", "draft" -> "draft"
        "dikonfirmasi", "confirmed" -> "confirmed"
        "disiapkan", "preparing" -> "preparing"
        "siap diambil", "ready" -> "ready"
        "disewa", "berlangsung", "ongoing" -> "ongoing"
        "selesai", "completed" -> "completed"
        "dibatalkan", "cancelled" -> "cancelled"
        else -> "draft"
    }
}