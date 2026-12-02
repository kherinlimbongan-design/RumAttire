package com.example.rumattire

import android.content.Context
import android.os.Build
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// ============================================================
// APP ROLE
// ============================================================

enum class AppRole(val label: String) {
    OWNER("Owner"),
    EMPLOYEE("Employee");

    companion object {
        // Role yang tidak dikenal tidak boleh otomatis mendapat hak Owner.
        fun fromStored(value: String?): AppRole {
            return values().firstOrNull { it.name == value } ?: EMPLOYEE
        }
    }
}

// ============================================================
// LOCAL ACCOUNT
// ============================================================

internal data class LocalAccount(
    val name: String,
    val email: String,
    val passwordChangedAt: Long
)

// ============================================================
// LOCAL ACCOUNTS MANAGER
// Autentikasi dan pendaftaran akun dilakukan oleh Laravel.
// SharedPreferences hanya menyimpan data sesi/profil ringan.
// ============================================================

internal class LocalAccounts(context: Context) {

    private val appContext = context.applicationContext

    private val prefs = appContext.getSharedPreferences(
        "rum_attire_local",
        Context.MODE_PRIVATE
    )

    private val tokenStore = SecureTokenStore(appContext)

    @Volatile
    var lastErrorMessage: String? = null
        private set

    companion object {
        private const val TAG = "RumAttireAuth"
    }

    // ========================================================
    // ONBOARDING
    // ========================================================

    var onboardingComplete: Boolean
        get() = prefs.getBoolean("onboarding_complete", false)
        set(value) {
            prefs.edit()
                .putBoolean("onboarding_complete", value)
                .apply()
        }

    // ========================================================
    // ROLE SESSION
    // Role selalu berasal dari respons Laravel.
    // ========================================================

    val rememberedRole: AppRole
        get() = AppRole.fromStored(
            prefs.getString("session_role", null)
        )

    // ========================================================
    // NORMALIZE EMAIL
    // ========================================================

    private fun normalize(email: String): String {
        return email.trim().lowercase(Locale.ROOT)
    }

    // ========================================================
    // LOCAL PROFILE RECORD
    // ========================================================

    private fun record(email: String): JSONObject? {
        val raw = prefs.getString("account:${normalize(email)}", null)
            ?: return null

        return try {
            JSONObject(raw)
        } catch (error: Exception) {
            Log.e(TAG, "Data profil lokal tidak dapat dibaca.", error)
            null
        }
    }

    // ========================================================
    // RESTORE SESSION
    // ========================================================

    fun remembered(): LocalAccount? {
        if (!prefs.getBoolean("remember_session", false)) {
            return null
        }

        val email = prefs.getString("session_email", null)
            ?: return null

        if (tokenStore.read().isNullOrBlank()) {
            return null
        }

        return record(email)?.toAccount(email)
    }

    // ========================================================
    // LOGIN VIA LARAVEL SANCTUM
    // Role tidak dipilih pengguna. Laravel mengirim role resmi akun.
    // ========================================================

    @Synchronized
    fun login(
        email: String,
        password: String,
        remember: Boolean
    ): LocalAccount? {
        lastErrorMessage = null

        val normalizedEmail = normalize(email)
        if (normalizedEmail.isBlank() || password.isBlank()) {
            lastErrorMessage = "Email dan kata sandi wajib diisi."
            return null
        }

        Log.i(TAG, "Memulai login melalui Laravel.")

        val result = LaravelApiClient.login(
            email = normalizedEmail,
            password = password,
            deviceName = "Rum-Attire-Android-${Build.MODEL}"
        )

        if (result == null) {
            lastErrorMessage = LaravelApiClient.lastErrorMessage
                ?: "Login gagal. Periksa email, kata sandi, dan koneksi ke server."
            Log.w(TAG, "Login tidak berhasil.")
            return null
        }

        // Role dari backend adalah satu-satunya sumber kebenaran.
        val backendRole = when (result.role.trim().lowercase(Locale.ROOT)) {
            "owner" -> AppRole.OWNER
            "employee" -> AppRole.EMPLOYEE
            else -> null
        }

        if (backendRole == null) {
            lastErrorMessage = "Role akun tidak dikenali. Hubungi administrator Rum Attire."
            LaravelApiClient.logout(result.token)
            return null
        }

        val key = normalize(result.email)
        val accountJson = record(key) ?: JSONObject()
        val changedAt = accountJson.optLong(
            "password_changed",
            System.currentTimeMillis()
        )

        accountJson.put("name", result.name)
        accountJson.put("password_changed", changedAt)

        // Simpan token secara terenkripsi ketika Remember Me aktif.
        try {
            if (remember) {
                tokenStore.save(result.token)
            } else {
                tokenStore.clear()
            }
        } catch (error: Exception) {
            LaravelApiClient.logout(result.token)
            lastErrorMessage = "Token sesi tidak dapat disimpan dengan aman di perangkat."
            Log.e(TAG, "Token autentikasi gagal disimpan.", error)
            return null
        }

        val editor = prefs.edit()
            .putString("account:$key", accountJson.toString())
            .putString("session_role", backendRole.name)
            .putString("session_name", result.name)
            .putLong("session_user_id", result.userId)
            .putBoolean("remember_session", remember)

        if (remember) {
            editor.putString("session_email", key)
        } else {
            editor.remove("session_email")
        }

        if (!editor.commit()) {
            tokenStore.clear()
            LaravelApiClient.logout(result.token)
            lastErrorMessage = "Informasi sesi gagal disimpan di perangkat."
            Log.e(TAG, "Informasi sesi gagal disimpan.")
            return null
        }

        ActiveSessionToken.value = result.token

        Log.i(TAG, "Login Laravel berhasil sebagai ${backendRole.name}.")

        return LocalAccount(
            name = result.name,
            email = result.email,
            passwordChangedAt = changedAt
        )
    }

    // ========================================================
    // REGISTER EMPLOYEE VIA LARAVEL
    // API backend selalu menetapkan role employee.
    // Parameter phone dan atelier dipertahankan agar cocok dengan
    // RegisterScreen yang sudah ada. Keduanya belum disimpan karena
    // tabel users yang digunakan saat ini hanya memakai data akun inti.
    // ========================================================

    @Suppress("UNUSED_PARAMETER")
    @Synchronized
    fun register(
        name: String,
        email: String,
        phone: String,
        atelier: String,
        password: String
    ): Boolean {
        lastErrorMessage = null

        if (name.isBlank() || email.isBlank() || password.length < 8) {
            lastErrorMessage = "Nama, email, dan kata sandi minimal 8 karakter wajib diisi."
            return false
        }

        val registered = LaravelApiClient.registerEmployee(
            name = name.trim(),
            email = normalize(email),
            password = password
        )

        if (!registered) {
            lastErrorMessage = LaravelApiClient.lastErrorMessage
                ?: "Pendaftaran employee gagal."
        }

        return registered
    }

    // ========================================================
    // CHANGE PASSWORD
    // Fitur ini masih memerlukan endpoint perubahan password Laravel.
    // Akun backend tidak memiliki verifier password lokal, sehingga
    // fungsi ini belum mengubah kata sandi server.
    // ========================================================

    @Synchronized
    fun changePassword(
        email: String,
        current: String,
        replacement: String
    ): LocalAccount? {
        val key = normalize(email)
        val account = record(key) ?: return null

        if (!account.has("salt") || !account.has("verifier")) {
            lastErrorMessage = "Perubahan kata sandi akun server belum tersedia melalui endpoint Laravel."
            return null
        }

        if (!matches(account, current)) {
            lastErrorMessage = "Kata sandi lama tidak sesuai."
            return null
        }

        val salt = ByteArray(16).also {
            SecureRandom().nextBytes(it)
        }

        account.put("salt", encode(salt))
            .put("verifier", encode(derive(replacement, salt)))
            .put("password_changed", System.currentTimeMillis())

        val saved = prefs.edit()
            .putString("account:$key", account.toString())
            .commit()

        return if (saved) account.toAccount(key) else null
    }

    // ========================================================
    // SANCTUM TOKEN
    // ========================================================

    fun authToken(): String? {
        return ActiveSessionToken.value ?: tokenStore.read()
    }

    // ========================================================
    // LOGOUT LARAVEL
    // ========================================================

    @Synchronized
    fun logout(): Boolean {
        val authToken = authToken()

        // Nama preference mengikuti RumAttireFirebaseMessagingService.
        val firebasePreferences = appContext.getSharedPreferences(
            "rum_attire_firebase",
            Context.MODE_PRIVATE
        )

        val installationId = firebasePreferences.getString(
            "firebase_installation_id",
            null
        )

        if (!authToken.isNullOrBlank()) {
            if (!installationId.isNullOrBlank()) {
                LaravelApiClient.unregisterDeviceFid(authToken, installationId)
            }
            LaravelApiClient.logout(authToken)
        }

        ActiveSessionToken.value = null
        tokenStore.clear()

        return prefs.edit()
            .remove("session_email")
            .remove("session_role")
            .remove("session_name")
            .remove("session_user_id")
            .remove("remember_session")
            .commit()
    }

    // ========================================================
    // HELPERS
    // ========================================================

    private fun JSONObject.toAccount(email: String): LocalAccount {
        return LocalAccount(
            name = optString("name", email.substringBefore('@')),
            email = email,
            passwordChangedAt = optLong("password_changed")
        )
    }

    private fun matches(
        account: JSONObject,
        password: String
    ): Boolean {
        val salt = Base64.decode(
            account.getString("salt"),
            Base64.NO_WRAP
        )
        val expected = Base64.decode(
            account.getString("verifier"),
            Base64.NO_WRAP
        )

        return MessageDigest.isEqual(expected, derive(password, salt))
    }

    private fun encode(bytes: ByteArray): String {
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun derive(
        password: String,
        salt: ByteArray
    ): ByteArray {
        val passwordChars = password.toCharArray()
        val spec = PBEKeySpec(passwordChars, salt, 600_000, 256)
        passwordChars.fill('\u0000')

        return try {
            SecretKeyFactory
                .getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}
