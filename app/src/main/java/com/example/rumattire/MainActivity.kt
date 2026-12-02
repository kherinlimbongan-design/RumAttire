package com.example.rumattire

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.example.rumattire.ui.theme.Typography
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Log.d(FCM_TAG, "Izin notifikasi diberikan.")
        } else {
            Log.w(FCM_TAG, "Izin notifikasi tidak diberikan. Push dapat diterima, tetapi notifikasi visual dibatasi Android.")
        }

        registerFirebaseInstallation()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()
        requestNotificationPermissionAndRegisterFirebase()

        val bars = SystemBarStyle.light(
            android.graphics.Color.TRANSPARENT,
            0xFFF7F2E9.toInt()
        )
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val accounts = LocalAccounts(applicationContext)
        val workspace = ViewModelProvider(this)[OwnerWorkspace::class.java]
        if (savedInstanceState != null && workspace.account == null) {
            accounts.remembered()?.let { remembered ->
                workspace.open(
                    account = remembered,
                    useOfflineFallback = accounts.authToken().isNullOrBlank()
                )
            }
        }

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF4A3328),
                    background = Color(0xFFF7F2E9),
                    surface = Color(0xFFFCF9F3)
                ),
                typography = Typography
            ) {
                RumAttireApp(accounts, workspace)
            }
        }
    }

    private fun requestNotificationPermissionAndRegisterFirebase() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            registerFirebaseInstallation()
        }
    }

    private fun registerFirebaseInstallation() {
        try {
            FirebaseMessaging.getInstance()
                .register()
                .addOnSuccessListener {
                    Log.d(FCM_TAG, "Pendaftaran instalasi Firebase berhasil diminta. Menunggu FID dari FirebaseMessagingService.")
                }
                .addOnFailureListener { error ->
                    Log.e(FCM_TAG, "Gagal mendaftarkan instalasi Firebase.", error)
                }
        } catch (error: Exception) {
            Log.e(FCM_TAG, "Terjadi kesalahan saat memulai pendaftaran Firebase.", error)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                FCM_CHANNEL_ID,
                "Notifikasi Rum Attire",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pemberitahuan pesanan dan aktivitas Rum Attire"
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val FCM_TAG = "RumAttireFCM"
        private const val FCM_CHANNEL_ID = "rum_attire_notifications"
    }
}

private val ownerTabs = listOf("home", "inventory", "orders", "boxes", "more")
private val ownerTabLabels = listOf("Beranda", "Inventori", "Pesanan", "Box", "Lainnya")

private val employeeTabs = listOf(
    "home",
    "employeeOrders",
    "employeeScan",
    "employeeNotifications",
    "employeeMore"
)

private val employeeTabLabels = listOf(
    "Tugas",
    "Pesanan",
    "Scan",
    "Notifikasi",
    "Lainnya"
)

@Composable
private fun RumAttireApp(accounts: LocalAccounts, workspace: OwnerWorkspace) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stack by rememberSaveable { mutableStateOf(arrayListOf("splash")) }
    var loginEmail by rememberSaveable { mutableStateOf("") }
    // ROLE AKTIF
    var activeRoleName by rememberSaveable {
        mutableStateOf(AppRole.OWNER.name)
    }
    val activeRole = AppRole.fromStored(activeRoleName)
    // ID BOX & ORDER AKTIF EMPLOYEE
    var employeeBoxId by rememberSaveable {
        mutableStateOf("")
    }
    var employeeOrderCode by rememberSaveable {
        mutableStateOf("")
    }
    var busy by remember { mutableStateOf(false) }
    var showLogout by rememberSaveable { mutableStateOf(false) }
    val account = workspace.account
    val requested = stack.last()
    val entryRoutes = setOf("splash", "onboarding", "login", "register", "help")
    val route = if (account == null && requested !in entryRoutes) "login" else requested
    val section = route.substringBefore('/')
    val id = route.substringAfter('/', "")
    val notifyUser: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }

    // Sinkronisasi otomatis dengan server Laravel setiap sesi aktif atau berpindah role
    LaunchedEffect(account?.email, activeRoleName) {
        val currentAcc = account ?: return@LaunchedEffect
        val token = accounts.authToken()
        if (token.isNullOrBlank()) {
            workspace.enableOfflineFallbackIfDisconnected()
            notifyUser("Token server VPS tidak ditemukan untuk ${currentAcc.email}. Menampilkan mode lokal.")
        } else if (!workspace.serverConnected && !workspace.isSyncing) {
            val ok = workspace.syncFromServer(token)
            if (!ok || workspace.lastSyncError != null) {
                notifyUser(workspace.lastSyncError ?: "Gagal memuat data terbaru dari VPS.")
            }
        }
    }

    fun go(next: String) {
        if (route != next) stack = ArrayList(stack + next)
    }

    fun back() {
        if (stack.size > 1) stack = ArrayList(stack.dropLast(1))
        else if (workspace.account != null && route != "home") stack = arrayListOf("home")
    }

    fun tab(index: Int) {
        if (activeRole == AppRole.OWNER) {
            val target = ownerTabs.getOrNull(index) ?: return
            stack = if (target == "home") {
                arrayListOf("home")
            } else {
                arrayListOf("home", target)
            }
        } else {
            val target = employeeTabs.getOrNull(index) ?: return
            stack = if (target == "home") {
                arrayListOf("home")
            } else {
                arrayListOf("home", target)
            }
        }
    }

    fun tabLabel(label: String) {
        if (activeRole == AppRole.OWNER) {
            tab(ownerTabLabels.indexOf(label))
        } else {
            tab(employeeTabLabels.indexOf(label))
        }
    }

    fun loginRoot() { stack = arrayListOf("login") }

    fun restoreOrLogin() {
        val remembered = workspace.account ?: accounts.remembered()
        if (remembered != null) {
            activeRoleName = accounts.rememberedRole.name
            val token = accounts.authToken()
            workspace.open(
                account = remembered,
                useOfflineFallback = token.isNullOrBlank()
            )
            stack = arrayListOf("home")
            if (!token.isNullOrBlank()) {
                scope.launch {
                    val ok = workspace.syncFromServer(token)
                    if (!ok || workspace.lastSyncError != null) {
                        notifyUser(workspace.lastSyncError ?: "Gagal menyinkronkan data VPS.")
                    }
                }
            }
        } else {
            loginRoot()
        }
    }

    fun authenticate(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                notifyUser("Tidak dapat memproses autentikasi. Periksa koneksi dan konfigurasi server Rum Attire.")
            } finally {
                busy = false
            }
        }
    }

    fun performLogout(currentAccount: LocalAccount) {
        authenticate {
            val success = withContext(Dispatchers.IO) {
                accounts.logout()
            }
            if (success) {
                showLogout = false
                loginEmail = currentAccount.email
                activeRoleName = AppRole.OWNER.name
                employeeBoxId = ""
                employeeOrderCode = ""
                workspace.reset(loadOfflineSeeds = false)
                loginRoot()
            } else {
                notifyUser("Sesi belum dapat diakhiri.")
            }
        }
    }

    fun openBox(code: String) {
        val normalized = code.trim().uppercase(Locale.ROOT)
        if (workspace.boxes.containsKey(normalized)) {
            go("box/$normalized")
        } else {
            val token = accounts.authToken()
            scope.launch {
                val resolved = workspace.scanBoxRemote(token, normalized)
                if (resolved != null) {
                    go("box/$resolved")
                } else {
                    notifyUser("Box $normalized tidak ditemukan.")
                }
            }
        }
    }

    val notifications: () -> Unit = {
        if (activeRole == AppRole.OWNER) {
            go("notifications")
        } else {
            go("employeeNotifications")
        }
    }

    BackHandler(enabled = busy || stack.size > 1 || requested != route) {
        if (!busy) {
            if (requested != route) loginRoot() else back()
        }
    }

    key(route) {
        when (section) {
            "splash" -> {
                MaterialTheme(colorScheme = splashColorScheme) { SplashScreen() }
                LaunchedEffect(Unit) {
                    delay(2_000)
                    if (accounts.onboardingComplete) restoreOrLogin()
                    else stack = arrayListOf("onboarding")
                }
            }

            "onboarding" -> RumAttireOnboarding(onFinished = {
                accounts.onboardingComplete = true
                restoreOrLogin()
            })

            "login" -> LoginScreen(
                modifier = Modifier.safeDrawingPadding().imePadding(),
                initialEmail = loginEmail,
                submitting = busy,
                onRegisterClick = {
                    loginRoot()
                    go("register")
                },
                onForgotPasswordClick = {
                    if (!busy) {
                        loginRoot()
                        go("help")
                    }
                },
                onLoginClick = { email, password, remember ->
                    if (
                        !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ||
                        password.isBlank()
                    ) {
                        notifyUser("Isi email dan kata sandi yang valid.")
                    } else authenticate {
                        val loggedIn = withContext(Dispatchers.IO) {
                            accounts.login(
                                email = email,
                                password = password,
                                remember = remember
                            )
                        }

                        if (loggedIn == null) {
                            notifyUser(
                                accounts.lastErrorMessage
                                    ?: "Login gagal. Periksa email, kata sandi, dan koneksi ke server."
                            )
                        } else {
                            activeRoleName = accounts.rememberedRole.name
                            val token = accounts.authToken()
                            workspace.open(
                                account = loggedIn,
                                useOfflineFallback = token.isNullOrBlank()
                            )
                            if (!token.isNullOrBlank()) {
                                val synced = workspace.syncFromServer(token)
                                if (!synced || workspace.lastSyncError != null) {
                                    notifyUser(
                                        workspace.lastSyncError
                                            ?: "Gagal memuat data terbaru dari VPS."
                                    )
                                }
                            } else {
                                notifyUser("Akun masuk secara lokal tanpa token VPS. Pastikan akun karyawan terdaftar di server.")
                            }
                            loginEmail = ""
                            stack = arrayListOf("home")
                        }
                    }
                }
            )

            "register" -> RegisterScreen(
                modifier = Modifier.safeDrawingPadding().imePadding(),
                onBackClick = { if (!busy) loginRoot() },
                onLoginClick = { if (!busy) loginRoot() },
                onRegisterClick = { name, email, phone, atelier, password ->
                    if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                        notifyUser("Masukkan alamat email yang valid.")
                    } else authenticate {
                        val registered = withContext(Dispatchers.IO) {
                            accounts.register(name, email, phone, atelier, password)
                        }
                        if (registered) {
                            loginEmail = email.trim()
                            notifyUser("Pendaftaran berhasil. Silakan masuk.")
                            loginRoot()
                        } else notifyUser(accounts.lastErrorMessage ?: "Pendaftaran gagal. Periksa data dan koneksi server.")
                    }
                }
            )

            "help" -> WorkspacePage("Bantuan masuk", ::back) {
                Text("Hubungi admin atelier jika lupa kata sandi.")
                Text("Pemulihan lewat email memerlukan layanan akun Rum Attire.")
            }

            "home" -> if (
                account != null &&
                activeRole == AppRole.EMPLOYEE
            ) {
                LaunchedEffect(Unit) {
                    val token = accounts.authToken()
                    if (!token.isNullOrBlank() && !workspace.isSyncing) {
                        workspace.syncFromServer(token)
                    }
                }

                val dashState = workspace.employeeDashboardState(account.name)
                EmployeeDashboardScreen(
                    state = dashState,
                    onNotificationClick = notifications,
                    onPreparationClick = { go("employeeOrders") },
                    onScanClick = { go("employeeScan") },
                    onReturnsClick = {
                        val targetReturn = workspace.activeReturnOrders().firstOrNull()
                        if (targetReturn != null) {
                            employeeOrderCode = targetReturn.orderId
                        }
                        go("employeeReturns")
                    },
                    onOrderClick = { go("employeeOrders") },
                    onContinueChecklist = {
                        val targetPrep = workspace.activePreparationOrders().firstOrNull()
                        if (targetPrep != null) {
                            employeeOrderCode = targetPrep.orderId
                        }
                        go("employeeChecklist")
                    },
                    onReturnClick = {
                        val targetReturn = workspace.activeReturnOrders().firstOrNull()
                        if (targetReturn != null) {
                            employeeOrderCode = targetReturn.orderId
                        }
                        go("employeeReturns")
                    },
                    onTabSelected = { selectedTab ->
                        tab(selectedTab.ordinal)
                    }
                )
            } else if (account != null) {
                val waiting = workspace.orders.values
                    .filter { workspace.status(it) == "Menunggu konfirmasi" }
                    .sortedBy { it.orderId }
                val unpaid = workspace.payments.values
                    .filter { it.remainingAmount > 0 }.sortedBy { it.orderId }
                val received = workspace.payments.values.sumOf { it.amountReceived }
                val total = received + unpaid.sumOf { it.remainingAmount } +
                        workspace.orders.values.filter { it.orderId !in workspace.payments }
                            .sumOf { workspace.total(it.orderId) }
                val firstUnpaid = unpaid.firstOrNull()
                BerandaScreen(
                    greeting = "Selamat datang, ${account.name}",
                    dateLabel = "OWNER · " + formatOrderDate(System.currentTimeMillis(), "EEEE, d MMMM")
                        .uppercase(Locale("id", "ID")),
                    pendingOrderText = "${waiting.size} pesanan menunggu konfirmasi Anda",
                    receivedPercent = if (total == 0L) 0 else (100.0 * received / total).toInt(),
                    receivedAmount = workspaceMoney(received),
                    totalOrderText = "${workspace.orders.size} pesanan · total ${workspaceMoney(total)}",
                    actionCount = waiting.size + unpaid.size,
                    approvalDetail = waiting.firstOrNull()?.let { "${it.customerName} · ${it.orderId}" }
                        ?: "Belum ada pesanan siap dikonfirmasi",
                    approvalBadge = "${waiting.size} pesanan",
                    paymentTitle = firstUnpaid?.let {
                        "Pelunasan ${workspace.orders[it.orderId]?.customerName.orEmpty()} · ${workspaceMoney(it.remainingAmount)}"
                    } ?: "Tidak ada sisa tagihan",
                    paymentDetail = "Buka Pembayaran",
                    preparingCount = workspace.orders.values.count {
                        workspace.status(it) in setOf("Menunggu persiapan", "Sedang diperiksa")
                    },
                    returnCount = workspace.orders.values.count {
                        it.orderId in workspace.payments && it.type == EditOrderType.Rental
                    },
                    activeCount = workspace.orders.size,
                    onNotificationClick = notifications,
                    onPendingOrderClick = { tab(2) },
                    onApprovalClick = { waiting.firstOrNull()?.let { go("order/${it.orderId}") } ?: tab(2) },
                    onPaymentClick = { go("payments") },
                    onNavSelected = ::tab,
                    onSummaryClick = { index ->
                        when (index) {
                            0 -> go("preparation")
                            1 -> go("returns")
                            else -> tab(2)
                        }
                    }
                )
            }

            // ============================================================
            // EMPLOYEE - PESANAN
            // ============================================================

            "employeeOrders" -> {
                LaunchedEffect(Unit) {
                    val token = accounts.authToken()
                    if (!token.isNullOrBlank() && !workspace.isSyncing) {
                        workspace.syncFromServer(token)
                    }
                }

                val empOrders = workspace.employeeOrderItems()
                EmployeeOrdersScreen(
                    orders = empOrders,
                    onNotificationClick = notifications,
                    onOrderClick = { selected ->
                        employeeOrderCode = selected.id
                        go("employeeChecklist")
                    },
                    onTabClick = ::tabLabel
                )
            }

            // ============================================================
            // EMPLOYEE - CHECKLIST PERSIAPAN
            // ============================================================

            "employeeChecklist" -> {
                val targetCode = employeeOrderCode
                    .ifBlank { workspace.activePreparationOrders().firstOrNull()?.orderId.orEmpty() }
                    .trim().uppercase(Locale.ROOT)
                val targetOrder = workspace.orders[targetCode]
                var loading by remember(targetCode) { mutableStateOf(true) }
                var error by remember(targetCode) { mutableStateOf<String?>(null) }
                var retry by remember(targetCode) { mutableStateOf(0) }
                val checklist = workspace.checklists["$targetCode|preparation"]
                val products = workspace.preparationProductsForOrder(targetCode)

                LaunchedEffect(targetCode, retry) {
                    loading = true
                    error = null
                    try {
                        val token = accounts.authToken()
                        if (token.isNullOrBlank() || targetCode.isBlank()) {
                            error = "Sesi login atau pesanan tidak tersedia."
                        } else {
                            while (workspace.isSyncing) delay(100)
                            workspace.syncFromServer(token)
                            val remote = workspace.ensureOrderChecklistRemote(
                                authToken = token,
                                orderCode = targetCode,
                                type = "preparation"
                            )
                            if (remote == null || remote.details.isEmpty()) {
                                error = "Checklist belum tersedia di server."
                            }
                        }
                    } finally {
                        loading = false
                    }
                }

                when {
                    loading -> WorkspacePage("Checklist persiapan", ::back) {
                        CircularProgressIndicator()
                        Text("Memuat barang dari server...")
                    }
                    error != null -> WorkspacePage("Checklist persiapan", ::back) {
                        Text(error.orEmpty())
                        Button(onClick = { retry++ }) { Text("Coba lagi") }
                    }
                    busy -> WorkspacePage("Mengirim checklist", {}) {
                        CircularProgressIndicator()
                        Text("Menyimpan hasil pemeriksaan...")
                    }
                    checklist?.status == "completed" -> WorkspacePage("Checklist selesai", ::back) {
                        Text("#$targetCode")
                        Text("Hasil pemeriksaan sudah dikirim ke owner.")
                        products.forEach { product ->
                            Text("${product.name} - " + when (product.answer) {
                                ProductAnswer.AVAILABLE -> "Ada"
                                ProductAnswer.UNAVAILABLE -> "Tidak mencukupi"
                                ProductAnswer.UNANSWERED -> "Belum diperiksa"
                            })
                        }
                    }
                    else -> ChecklistPersiapanScreen(
                        orderId = "#$targetCode",
                        customerName = targetOrder?.customerName ?: "Pelanggan",
                        orderType = targetOrder?.packageName?.ifBlank { "Sewa" } ?: "Sewa",
                        pickupDate = targetOrder?.let {
                            "Ambil " + formatOrderDate(it.pickupDateTime, "d MMM, HH.mm")
                        } ?: "-",
                        initialProducts = products,
                        onItemChecked = {},
                        onBackClick = ::back,
                        onSendToOwner = { answers ->
                            authenticate {
                                val (ok, message) = workspace.completePreparationRemote(
                                    authToken = accounts.authToken(),
                                    orderCode = targetCode,
                                    products = answers
                                )
                                notifyUser(message)
                                if (ok) {
                                    tab(1)
                                } else {
                                    retry++
                                }
                            }
                        }
                    )
                }
            }

            // ============================================================
            // EMPLOYEE - RETURN MANAGEMENT
            // ============================================================

            "employeeReturns" -> {
                val targetCode = employeeOrderCode
                    .ifBlank {
                        workspace.activeReturnOrders().firstOrNull()?.orderId
                            ?: workspace.orders.keys.firstOrNull().orEmpty()
                    }
                    .trim()
                    .uppercase(Locale.ROOT)
                val targetOrder = workspace.orders[targetCode]

                val returnItems = remember(
                    targetCode,
                    targetOrder,
                    targetOrder?.items,
                    workspace.inventory.size,
                    workspace.checklists["$targetCode|return"]
                ) {
                    workspace.returnItemsForOrder(targetCode)
                }

                LaunchedEffect(targetCode, returnItems.isEmpty()) {
                    val token = accounts.authToken()
                    if (!token.isNullOrBlank() && !workspace.isSyncing && targetCode.isNotBlank()) {
                        if (targetOrder == null || returnItems.isEmpty()) {
                            workspace.syncFromServer(token)
                        }
                        workspace.ensureOrderChecklistRemote(
                            authToken = token,
                            orderCode = targetCode,
                            type = "return"
                        )
                    }
                }

                ReturnManagementEmployeeScreen(
                    orderId = if (targetCode.isNotBlank()) "#$targetCode" else "-",
                    customerName = targetOrder?.customerName ?: "Pelanggan",
                    returnSubtitle = targetOrder?.let {
                        "Sewa · kembali " + formatOrderDate(it.returnDateTime, "d MMM · HH.mm")
                    } ?: "Sewa · pengembalian hari ini",
                    employeeName = account?.name ?: "Employee",
                    initialItems = returnItems,
                    onBack = ::back,
                    onItemStatusChanged = { itemId, conditionName ->
                        if (targetCode.isNotBlank()) {
                            scope.launch {
                                workspace.updateReturnItemRemote(
                                    authToken = accounts.authToken(),
                                    orderCode = targetCode,
                                    itemId = itemId,
                                    conditionName = conditionName,
                                    note = null
                                )
                            }
                        }
                    },
                    onAddDamagePhoto = { itemId ->
                        notifyUser("Catatan foto kerusakan dicatat untuk item #$itemId")
                    },
                    onFinishReturn = { results ->
                        if (busy) return@ReturnManagementEmployeeScreen
                        busy = true
                        scope.launch {
                            try {
                                val (_, msg) = workspace.completeReturnRemote(
                                    authToken = accounts.authToken(),
                                    orderCode = targetCode,
                                    results = results
                                )
                                notifyUser(msg)
                                stack = arrayListOf("home")
                            } finally {
                                busy = false
                            }
                        }
                    }
                )
            }

            // ============================================================
            // EMPLOYEE - QR SCANNER
            // ============================================================

            "employeeScan" -> ScanEmployeeScreen(
                onNotificationClick = notifications,
                onNavigate = ::tabLabel,
                onScanResult = { value, _ ->
                    val scanned = value.trim().uppercase(Locale.ROOT)
                    val token = accounts.authToken()
                    scope.launch {
                        val resolved = workspace.scanBoxRemote(token, scanned) ?: scanned
                        employeeBoxId = resolved
                        notifyUser("QR berhasil dipindai: $employeeBoxId")
                        go("employeeBoxDetail")
                    }
                }
            )

            // ============================================================
            // EMPLOYEE - CARI BOX
            // ============================================================

            "employeeBoxSearch" -> {
                LaunchedEffect(Unit) {
                    val token = accounts.authToken()
                    if (!token.isNullOrBlank() && !workspace.serverConnected && !workspace.isSyncing) {
                        workspace.syncFromServer(token)
                    }
                }

                val defaultSearchBox = employeeBoxId.ifBlank {
                    workspace.boxes.keys.sorted().firstOrNull().orEmpty()
                }

                CariBoxEmployeeScreen(
                    onScanQr = { go("employeeScan") },
                    onNotification = notifications,
                    onNavigate = ::tabLabel,
                    onOpenBox = { boxId ->
                        val normalized = boxId.trim().uppercase(Locale.ROOT)
                        scope.launch {
                            val resolved = workspace.scanBoxRemote(accounts.authToken(), normalized) ?: normalized
                            employeeBoxId = resolved
                            go("employeeBoxDetail")
                        }
                    },
                    initialBoxId = defaultSearchBox
                )
            }

            // ============================================================
            // EMPLOYEE - DETAIL BOX
            // ============================================================

            "employeeBoxDetail" -> {
                val activeBoxCode = employeeBoxId.ifBlank {
                    workspace.boxes.keys.sorted().firstOrNull().orEmpty()
                }
                DetailBoxEmployeeScreen(
                    box = workspace.employeeBoxDetail(activeBoxCode),
                    onBack = ::back,
                    onScanAnotherBox = { go("employeeScan") }
                )
            }

            // ============================================================
            // EMPLOYEE - NOTIFICATIONS
            // ============================================================

            "employeeNotifications" -> NotificationsEmployeeScreen(
                onMarkAllRead = {
                    notifyUser("Semua notifikasi sudah dibaca.")
                },
                onNotificationClick = {},
                onNotificationAction = { notification ->
                    when (notification.action) {
                        EmployeeNotificationAction.OPEN_CHECKLIST,
                        EmployeeNotificationAction.RECHECK_ITEMS -> {
                            go("employeeChecklist")
                        }
                        EmployeeNotificationAction.START_RETURN_INSPECTION -> {
                            go("employeeReturns")
                        }
                        EmployeeNotificationAction.VIEW_ORDER -> {
                            go("employeeOrders")
                        }
                    }
                },
                onBottomNavigationClick = { destination ->
                    tab(destination.ordinal)
                }
            )

            // ============================================================
            // EMPLOYEE - LAINNYA
            // ============================================================

            "employeeMore" -> if (account != null) {
                EmployeeMoreScreen(
                    name = account.name,
                    email = account.email,
                    onOpenProfile = { go("profile") },
                    onOpenNotifications = notifications,
                    onOpenAbout = { go("about") },
                    onLogout = { showLogout = true },
                    onNavigate = ::tabLabel
                )

                if (showLogout) {
                    LogoutDialog(
                        accountName = account.name,
                        accountEmail = account.email,
                        onDismiss = {
                            if (!busy) showLogout = false
                        },
                        onConfirmLogout = {
                            performLogout(account)
                        }
                    )
                }
            }

            // ============================================================
            // OWNER - INVENTORY
            // ============================================================

            "inventory" -> InventoriScreen(
                onBackClick = ::back,
                onNotificationClick = notifications,
                onAddItemClick = { go("editItem") },
                onItemClick = { go("item/$it") },
                onNavSelected = ::tab,
                items = workspace.inventory.values.sortedBy { it.sku }.map(::inventoryListItem)
            )

            "item" -> workspace.inventory[id]?.let { item ->
                DetailInventoriScreen(
                    itemCode = id,
                    item = item,
                    history = workspace.itemHistory[id].orEmpty(),
                    onBackClick = ::back,
                    onMoveBoxClick = { go("moveItem/$id") },
                    onEditItemClick = { go("editItem/$id") },
                    onViewBoxClick = { openBox(item.box.id) }
                )
            } ?: MissingRecord(::back)

            "editItem" -> {
                val item = workspace.inventory[id]
                if (item == null && id.isNotEmpty()) {
                    MissingRecord(::back)
                } else {
                    val draft = item ?: SampleItem.copy(
                        name = "", sku = "", size = "", color = "", stock = 0,
                        box = InventoryEditBox("", ""), photoName = "Belum ada foto"
                    )
                    EditInventoryItemScreen(
                        initialItem = draft,
                        categories = workspace.inventory.values.map { it.category }.distinct()
                            .ifEmpty { listOf("Gaun", "Kebaya", "Jas", "Aksesoris") },
                        boxes = workspace.boxes.keys.sorted().map(workspace::editBox),
                        scanIntent = Intent(context, ScanQrActivity::class.java),
                        creating = item == null,
                        onCancel = ::back,
                        onSave = { updated ->
                            if (busy) return@EditInventoryItemScreen
                            busy = true
                            scope.launch {
                                try {
                                    val (ok, msg) = workspace.saveItemRemote(
                                        authToken = accounts.authToken(),
                                        originalSku = item?.sku,
                                        item = updated
                                    )
                                    notifyUser(msg)
                                    if (ok) {
                                        val cleanSku = updated.sku.trim().uppercase(Locale.ROOT)
                                        if (item != null && !item.sku.equals(cleanSku, ignoreCase = true)) {
                                            stack = arrayListOf("home", "inventory", "item/$cleanSku")
                                        } else {
                                            back()
                                        }
                                    }
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    )
                }
            }

            "moveItem" -> workspace.inventory[id]?.let { item ->
                WorkspacePage("Pindah box · $id", ::back) {
                    workspace.boxes.values.sortedBy { it.code }.forEach { box ->
                        OutlinedButton(
                            onClick = {
                                if (busy) return@OutlinedButton
                                busy = true
                                scope.launch {
                                    try {
                                        val (ok, msg) = workspace.saveItemRemote(
                                            authToken = accounts.authToken(),
                                            originalSku = id,
                                            item = item.copy(box = workspace.editBox(box.code))
                                        )
                                        notifyUser(msg)
                                        if (ok) back()
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = box.code != item.box.id && !busy
                        ) { Text("${box.code} · ${box.location}") }
                    }
                }
            } ?: MissingRecord(::back)

            // ============================================================
            // OWNER - BOXES
            // ============================================================

            "boxes" -> BoxManagementScreen(
                onBackClick = ::back,
                onNotificationClick = notifications,
                onBoxClick = ::openBox,
                onAddBoxClick = { go("addBox") },
                onScanQrClick = { go("scan") },
                onNavSelected = ::tab,
                boxes = workspace.boxes.values.sortedBy { it.code }.map { box ->
                    val contents = workspace.contents(box.code)
                    if (contents.isNotEmpty()) {
                        box.copy(
                            itemCount = "${contents.size} item",
                            contents = "Isi: " + contents.joinToString(", ") { it.name }
                        )
                    } else {
                        box
                    }
                }
            )

            "box" -> workspace.boxes[id]?.let { box ->
                DetailBoxScreen(
                    boxCode = box.code,
                    box = box,
                    items = workspace.contents(id),
                    onBackClick = ::back,
                    onNotificationClick = notifications,
                    onPrintQrClick = { go("printBox/$id") },
                    onManageContentClick = { go("manageBox/$id") },
                    onItemClick = { go("item/$it") },
                    onNavSelected = ::tab
                )
            } ?: MissingRecord(::back)

            "addBox" -> {
                val nextId = generateSequence(1) { it + 1 }
                    .map { "BOX-" + it.toString().padStart(3, '0') }
                    .first { it !in workspace.boxes }
                AddBoxScreen(
                    idBox = nextId,
                    initialNamaBox = "",
                    onBack = ::back,
                    onCancel = ::back,
                    onNotification = notifications,
                    onNavigate = ::tabLabel,
                    onSave = { form ->
                        if (form.namaBox.isBlank()) {
                            notifyUser("Nama box harus diisi.")
                        } else if (!busy) {
                            busy = true
                            scope.launch {
                                try {
                                    val (ok, msg) = workspace.addBoxRemote(
                                        authToken = accounts.authToken(),
                                        boxCode = form.idBox,
                                        label = form.namaBox,
                                        location = form.lokasiPenyimpanan
                                    )
                                    notifyUser(msg)
                                    if (ok) back()
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }
                )
            }

            "scan" -> ScanQrScreen(
                onBack = ::back,
                onNotification = notifications,
                onNavigate = ::tabLabel,
                onOpenBox = ::openBox,
                onManualEntry = { go("manualBox") }
            )

            "manualBox" -> ManualBoxScreen(::back, ::openBox)
            "printBox" -> if (id in workspace.boxes) PrintBoxScreen(id, ::back) else MissingRecord(::back)

            "manageBox" -> workspace.boxes[id]?.let { box ->
                WorkspacePage("Kelola isi ${box.code}", ::back) {
                    Text("Pilih barang untuk mengubah lokasi penyimpanannya.")
                    workspace.contents(id).forEach { item ->
                        OutlinedButton(onClick = { go("moveItem/${item.sku}") }, modifier = Modifier.fillMaxWidth()) {
                            Text("${item.name} · ${item.sku}")
                        }
                    }
                    Button(onClick = { tab(1) }) { Text("Buka inventori") }
                }
            } ?: MissingRecord(::back)

            "preparation", "returns" -> {
                val preparation = section == "preparation"
                val relevant = workspace.orders.values.filter {
                    if (preparation) workspace.status(it) in setOf("Menunggu persiapan", "Sedang diperiksa")
                    else it.orderId in workspace.payments && it.type == EditOrderType.Rental
                }.sortedBy { it.orderId }

                WorkspacePage(if (preparation) "Persiapan" else "Jadwal pengembalian", ::back) {
                    if (relevant.isEmpty()) Text("Belum ada pesanan pada daftar ini.")
                    relevant.forEach { order ->
                        OutlinedButton(
                            onClick = { go("order/${order.orderId}") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "${order.customerName} · " + if (preparation) workspace.status(order)
                                else formatOrderDate(order.returnDateTime, "d MMM yyyy · HH.mm")
                            )
                        }
                    }
                }
            }

            // ============================================================
            // OWNER - ORDERS & PAYMENTS
            // ============================================================

            "orders" -> PesananScreen(
                onBackClick = ::back,
                onNotificationClick = notifications,
                onCreateOrderClick = { go("editOrder") },
                onOrderClick = { go("order/$it") },
                onNavSelected = ::tab,
                orders = workspace.orders.values.sortedByDescending { it.orderId }.map {
                    orderListItem(it, workspace.status(it))
                }
            )

            "order" -> workspace.orders[id]?.let { order ->
                DetailPesananScreen(
                    orderCode = id,
                    order = order,
                    orderStatus = workspace.status(order),
                    payment = workspace.payments[id],
                    orderTotal = workspace.total(id),
                    onBackClick = ::back,
                    onNotificationClick = notifications,
                    onEditOrderClick = { go("editOrder/$id") },
                    onConfirmOrderClick = {
                        when {
                            id in workspace.payments -> go("payments")
                            order.items.isEmpty() ->
                                notifyUser("Tambahkan minimal 1 barang pada pesanan sebelum konfirmasi.")
                            else -> go("confirm/$id")
                        }
                    },
                    onItemClick = ::openBox
                )
            } ?: MissingRecord(::back)

            "editOrder" -> {
                val existing = workspace.orders[id]
                if (existing == null && id.isNotEmpty()) MissingRecord(::back)
                else {
                    val newId = generateSequence(1) { it + 1 }
                        .map { "RA-2026-" + it.toString().padStart(4, '0') }
                        .first { it !in workspace.orders }
                    val draft = existing ?: SampleEditOrder.copy(
                        orderId = newId, customerName = "", phone = "", packageName = "",
                        eventDate = System.currentTimeMillis(), pickupDateTime = System.currentTimeMillis(),
                        returnDateTime = System.currentTimeMillis() + 86_400_000L,
                        items = emptyList(), totalAmount = 0L
                    )
                    EditPesananScreen(
                        initialOrder = draft,
                        catalog = workspace.inventory.values.filter { it.stock > 0 }.map(::inventoryOrderItem),
                        creating = existing == null,
                        showTotalField = true,
                        totalEditable = id !in workspace.payments,
                        onCancel = ::back,
                        onSave = { result ->
                            val conflicts = orderConflicts(result.order, existing, workspace)
                            if (conflicts.isNotEmpty()) {
                                notifyUser("Stok tidak mencukupi pada tanggal tersebut: ${conflicts.joinToString()}.")
                            } else if (!busy) {
                                busy = true
                                scope.launch {
                                    try {
                                        val (ok, msg) = workspace.saveOrderRemote(
                                            authToken = accounts.authToken(),
                                            existing = existing,
                                            order = result.order
                                        )
                                        notifyUser(msg)
                                        if (ok) {
                                            workspace.notify(
                                                if (existing == null) "Pesanan dibuat" else "Pesanan diperbarui",
                                                "${result.order.customerName} · ${result.order.items.size} barang"
                                            )
                                            back()
                                        }
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        }
                    )
                }
            }

            "confirm" -> workspace.orders[id]?.let { order ->
                val total = workspace.total(id)
                if (id in workspace.payments || order.items.isEmpty()) {
                    MissingRecord(::back)
                } else {
                    KonfirmasiPesananScreen(
                        order = OrderConfirmationInfo(
                            id, order.customerName, order.type.label, order.packageName,
                            formatOrderDate(order.eventDate, "d MMM yyyy"),
                            formatOrderDate(order.pickupDateTime, "d MMM · HH.mm"),
                            total, order.items.count { it.alreadyValidated }, order.items.size
                        ),
                        initialDeposit = total / 2,
                        initialReceivedDate = confirmationSampleDate(3),
                        initialDueDate = order.pickupDateTime,
                        onCancel = ::back,
                        onConfirm = { confirmationResult ->
                            if (busy) return@KonfirmasiPesananScreen
                            busy = true
                            scope.launch {
                                try {
                                    val (ok, msg) = workspace.confirmOrderPaymentRemote(
                                        authToken = accounts.authToken(),
                                        orderCode = id,
                                        confirmation = confirmationResult
                                    )
                                    notifyUser(msg)
                                    if (ok) back()
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    )
                }
            } ?: MissingRecord(::back)

            "payments" -> WorkspacePaymentScreen(
                workspace = workspace,
                onBack = ::back,
                onNotification = notifications,
                onNavigate = ::tabLabel,
                onOpenOrder = { go("order/$it") },
                onRecordSettlement = { go("settle/$it") }
            )

            "settle" -> workspace.payments[id]?.let { payment ->
                WorkspacePage("Catat pelunasan", ::back) {
                    Text(id)
                    Text("Sisa tagihan ${workspaceMoney(payment.remainingAmount)}")
                    Button(
                        enabled = payment.remainingAmount > 0 && !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                try {
                                    val (ok, msg) = workspace.settlePaymentRemote(
                                        authToken = accounts.authToken(),
                                        orderCode = id
                                    )
                                    notifyUser(msg)
                                    if (ok) back()
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    ) { Text("Simpan pelunasan") }
                }
            } ?: MissingRecord(::back)

            "more" -> if (account != null) {
                LainnyaOwnerScreen(
                    name = account.name,
                    email = account.email,
                    avatarInitial = account.name.take(1).uppercase(),
                    paymentCount = workspace.payments.values.count { it.remainingAmount > 0 },
                    notificationCount = workspace.notices.size,
                    onOpenProfile = { go("profile") },
                    onOpenPayment = { go("payments") },
                    onOpenNotifications = notifications,
                    onOpenAbout = { go("about") },
                    onLogout = { showLogout = true },
                    onNavigate = ::tabLabel
                )

                if (showLogout) {
                    LogoutDialog(
                        accountName = account.name,
                        accountEmail = account.email,
                        onDismiss = { if (!busy) showLogout = false },
                        onConfirmLogout = {
                            performLogout(account)
                        }
                    )
                }
            }

            "profile" -> if (account != null) {
                ProfileScreen(
                    profile = ProfileUiData(
                        name = account.name,
                        email = account.email,
                        role = activeRole.label,
                        accessLabel = if (activeRole == AppRole.OWNER) {
                            "Akses Owner"
                        } else {
                            "Akses Employee"
                        },
                        passwordUpdatedLabel =
                            "Diubah " + formatOrderDate(
                                account.passwordChangedAt,
                                "d MMM yyyy"
                            )
                    ),
                    onBack = ::back,
                    onChangePassword = { go("password") }
                )
            }

            "password" -> if (account != null) {
                WorkspacePasswordScreen(busy, ::back) { current, replacement ->
                    authenticate {
                        val token = accounts.authToken()
                        val updated = withContext(Dispatchers.IO) {
                            if (!token.isNullOrBlank()) {
                                val (ok, msg) = LaravelApiClient.changePassword(token, current, replacement)
                                if (ok) account.copy(passwordChangedAt = System.currentTimeMillis())
                                else {
                                    withContext(Dispatchers.Main) { notifyUser(msg) }
                                    null
                                }
                            } else {
                                accounts.changePassword(account.email, current, replacement)
                            }
                        }
                        if (updated != null) {
                            workspace.account = updated
                            notifyUser("Kata sandi diperbarui.")
                            back()
                        }
                    }
                }
            }

            "about" -> AboutScreen(
                onBack = ::back,
                onNotifications = notifications,
                onNavigate = { destination ->
                    if (activeRole == AppRole.OWNER) {
                        tab(destination.ordinal)
                    } else {
                        val employeeIndex = when (destination) {
                            AboutDestination.Home -> 0
                            AboutDestination.Inventory,
                            AboutDestination.Orders -> 1
                            AboutDestination.Boxes -> 2
                            AboutDestination.More -> 4
                        }
                        tab(employeeIndex)
                    }
                },
                hasUnreadNotifications =
                    workspace.notices.isNotEmpty() ||
                            activeRole == AppRole.EMPLOYEE
            )

            "notifications" -> WorkspacePage("Notifikasi", ::back) {
                if (workspace.notices.isEmpty()) Text("Belum ada notifikasi pada sesi ini.")
                workspace.notices.forEach { notice ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(notice.title, style = MaterialTheme.typography.titleSmall)
                            Text(notice.detail, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            else -> MissingRecord(::back)
        }
    }
}

@Composable
private fun WorkspacePasswordScreen(
    busy: Boolean,
    onBack: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val valid = current.isNotEmpty() && replacement.length >= 8 && replacement == confirmation

    WorkspacePage("Ubah kata sandi", onBack = { if (!busy) onBack() }) {
        OutlinedTextField(current, { current = it }, label = { Text("Kata sandi lama") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(replacement, { replacement = it }, label = { Text("Kata sandi baru") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(confirmation, { confirmation = it }, label = { Text("Ulangi kata sandi baru") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Text("Gunakan minimal 8 karakter dan isi ulang kata sandi baru.")
        Button(onClick = { onSave(current, replacement) }, enabled = valid && !busy) {
            Text("Simpan kata sandi")
        }
    }
}
