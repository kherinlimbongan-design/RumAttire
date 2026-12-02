
package com.example.rumattire

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log

import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class RumAttireFirebaseMessagingService : FirebaseMessagingService() {

    companion object {

        private const val TAG = "RumAttireFCM"

        const val CHANNEL_ID = "rum_attire_notifications"

        private const val PREF_NAME = "rum_attire_firebase"
        private const val KEY_FID = "installation_id"
        private const val KEY_FID_UPDATED = "installation_id_updated_at"
    }


    /*
    |--------------------------------------------------------------------------
    | CALLBACK FIREBASE INSTALLATION ID
    |--------------------------------------------------------------------------
    */

    override fun onRegistered(installationId: String) {

        super.onRegistered(installationId)

        saveInstallationId(installationId)

        val maskedId = if (installationId.length > 6) {
            "..." + installationId.takeLast(6)
        } else {
            "ID tersimpan"
        }

        Log.i(
            TAG,
            "Firebase Installation ID diterima: $maskedId"
        )

        // Upload FID ke Laravel setelah login berhasil.
        registerInstallationToLaravel(installationId)
    }


    /*
    |--------------------------------------------------------------------------
    | MENYIMPAN FID LOKAL
    |--------------------------------------------------------------------------
    */

    private fun saveInstallationId(installationId: String) {

        val preferences = getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

        preferences.edit()
            .putString(KEY_FID, installationId)
            .putLong(KEY_FID_UPDATED, System.currentTimeMillis())
            .apply()
    }


    /*
    |--------------------------------------------------------------------------
    | MENGHUBUNGKAN FID KE AKUN LARAVEL
    |--------------------------------------------------------------------------
    */

    private fun registerInstallationToLaravel(
        installationId: String
    ) {

        Thread {

            try {

                // Gunakan token sesi aktif terlebih dahulu.
                val authToken = ActiveSessionToken.value
                    ?: SecureTokenStore(applicationContext).read()

                if (authToken.isNullOrBlank()) {

                    Log.i(
                        TAG,
                        "FID disimpan lokal. Belum ada sesi Laravel untuk didaftarkan."
                    )

                    return@Thread
                }

                val success = LaravelApiClient.registerDeviceFid(
                    authToken = authToken,
                    installationId = installationId
                )

                if (success) {

                    Log.i(
                        TAG,
                        "FID berhasil didaftarkan ke Laravel."
                    )

                } else {

                    Log.e(
                        TAG,
                        "Laravel belum berhasil menyimpan FID."
                    )
                }

            } catch (error: Exception) {

                Log.e(
                    TAG,
                    "Terjadi kesalahan saat mendaftarkan FID.",
                    error
                )
            }

        }.start()
    }


    /*
    |--------------------------------------------------------------------------
    | MENERIMA PESAN FIREBASE
    |--------------------------------------------------------------------------
    */

    override fun onMessageReceived(remoteMessage: RemoteMessage) {

        super.onMessageReceived(remoteMessage)

        Log.i(
            TAG,
            "Pesan Firebase berhasil diterima."
        )

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Rum Attire"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Kamu menerima notifikasi baru."

        showNotification(
            title = title,
            body = body,
            data = remoteMessage.data
        )
    }


    /*
    |--------------------------------------------------------------------------
    | MEMBUAT NOTIFICATION CHANNEL
    |--------------------------------------------------------------------------
    */

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Notifikasi Rum Attire",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {

                description =
                    "Notifikasi pesanan, checklist, dan aktivitas Rum Attire"
            }

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }


    /*
    |--------------------------------------------------------------------------
    | MENAMPILKAN NOTIFIKASI
    |--------------------------------------------------------------------------
    */

    private fun showNotification(
        title: String,
        body: String,
        data: Map<String, String>
    ) {

        createNotificationChannel()

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            Log.w(
                TAG,
                "Izin notifikasi belum diberikan."
            )

            return
        }

        val intent = Intent(
            this,
            MainActivity::class.java
        ).apply {

            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP

            putExtra(
                "notification_id",
                data["notification_id"]
            )

            putExtra(
                "notification_type",
                data["type"]
            )
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            this,
            CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_notifikasi)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(body)
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = System.currentTimeMillis().toInt()

        NotificationManagerCompat
            .from(this)
            .notify(notificationId, notification)

        Log.i(
            TAG,
            "Notifikasi berhasil ditampilkan."
        )
    }
}
