package com.example.rumattire

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

import com.google.firebase.messaging.FirebaseMessaging

@Composable
fun NotificationPermissionEffect(
    isLoggedIn: Boolean
) {
    val context = LocalContext.current

    // Meminta izin notifikasi.
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->

        if (isGranted) {

            Log.i(
                "RumAttireFCM",
                "Izin notifikasi berhasil diberikan."
            )

            // Setelah izin diberikan, daftarkan perangkat ke FCM.
            registerFcmInstallation()

        } else {

            Log.w(
                "RumAttireFCM",
                "Izin notifikasi belum diberikan."
            )
        }
    }

    LaunchedEffect(isLoggedIn) {

        if (!isLoggedIn) {
            return@LaunchedEffect
        }

        // Android di bawah versi 13 tidak memerlukan izin runtime.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {

            Log.i(
                "RumAttireFCM",
                "Memulai pendaftaran perangkat ke Firebase."
            )

            registerFcmInstallation()

            return@LaunchedEffect
        }

        // Periksa izin yang sudah ada.
        val permissionStatus = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        )

        if (permissionStatus == PackageManager.PERMISSION_GRANTED) {

            Log.i(
                "RumAttireFCM",
                "Izin notifikasi sudah diberikan sebelumnya."
            )

            registerFcmInstallation()

        } else {

            Log.i(
                "RumAttireFCM",
                "Meminta izin notifikasi kepada pengguna."
            )

            permissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }
}

// ==========================================
// MENDAFTARKAN PERANGKAT KE FIREBASE FCM
// ==========================================

private fun registerFcmInstallation() {

    FirebaseMessaging.getInstance()
        .register()
        .addOnSuccessListener {

            Log.i(
                "RumAttireFCM",
                "Pendaftaran perangkat ke Firebase berhasil."
            )
        }
        .addOnFailureListener { error ->

            Log.e(
                "RumAttireFCM",
                "Pendaftaran perangkat ke Firebase gagal.",
                error
            )
        }
}