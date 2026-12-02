package com.example.rumattire

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

internal data class WorkspaceNotice(val title: String, val detail: String)

internal class OwnerWorkspace : ViewModel() {
    var account by mutableStateOf<LocalAccount?>(null)
    private var workspaceEmail: String? = null

    val inventory = mutableStateMapOf<String, InventoryItemDraft>()
    val boxes = mutableStateMapOf<String, BoxItem>()
    val orders = mutableStateMapOf<String, EditOrderData>()
    val payments = mutableStateMapOf<String, OrderConfirmationResult>()
    val notices = mutableStateListOf<WorkspaceNotice>()
    val itemHistory = mutableStateMapOf<String, List<String>>()

    // Pemetaan ID database Laravel (VPS) <-> kode UI
    val remoteInventoryIds = mutableStateMapOf<String, Int>()
    val remoteInventoryPrices = mutableStateMapOf<String, Double>()
    val remoteBoxIds = mutableStateMapOf<String, Int>()
    val remoteBoxQrCodes = mutableStateMapOf<String, String>()
    val remoteBoxItemLines = mutableStateMapOf<String, RemoteBoxLine>()
    val remoteOrderIds = mutableStateMapOf<String, Int>()
    val remoteOrderBackendStatus = mutableStateMapOf<String, String>()
    val remotePaymentIds = mutableStateMapOf<String, Int>()

    // Checklist dari server Laravel: key = "$ORDER_CODE|$type" ("preparation" / "return")
    val checklists = mutableStateMapOf<String, RemoteChecklist>()

    var isSyncing by mutableStateOf(false)
    var lastSyncError by mutableStateOf<String?>(null)
    var serverConnected by mutableStateOf(false)

    fun open(account: LocalAccount, useOfflineFallback: Boolean = false) {
        if (workspaceEmail != account.email) {
            reset(loadOfflineSeeds = useOfflineFallback)
            workspaceEmail = account.email
        }
        this.account = account
    }

    fun reset(loadOfflineSeeds: Boolean = false) {
        account = null
        workspaceEmail = null
        clearWorkspaceCollections()
        serverConnected = false
        lastSyncError = null

        if (loadOfflineSeeds) {
            loadFallbackSeeds()
        }
    }

    private fun clearWorkspaceCollections() {
        inventory.clear()
        boxes.clear()
        orders.clear()
        payments.clear()
        notices.clear()
        itemHistory.clear()

        remoteInventoryIds.clear()
        remoteInventoryPrices.clear()
        remoteBoxIds.clear()
        remoteBoxQrCodes.clear()
        remoteBoxItemLines.clear()
        remoteOrderIds.clear()
        remoteOrderBackendStatus.clear()
        remotePaymentIds.clear()
        checklists.clear()
    }

    fun enableOfflineFallbackIfDisconnected() {
        if (!serverConnected && orders.isEmpty() && boxes.isEmpty() && inventory.isEmpty()) {
            loadFallbackSeeds()
        }
    }

    private fun loadFallbackSeeds() {
        boxItems.forEach { boxes[it.code] = it }
        boxes["BX-007"] = BoxItem("BX-007", "Box BX-007", "Lokasi belum dicatat", "", "")
        sampleItems.forEach { item ->
            inventory[item.sku] = InventoryItemDraft(
                item.name, item.sku, item.category,
                item.size.substringBefore(" ·"), item.size.substringAfter(" ·", ""),
                Regex("\\d+").find(item.stock)?.value?.toIntOrNull() ?: 0,
                editBox(item.boxCode),
                if (item.sku == SampleItem.sku) SampleItem.photoName else "Belum ada foto"
            )
        }
        SampleEditOrder.items.filterNot { it.sku in inventory }.forEach { item ->
            inventory[item.sku] = InventoryItemDraft(
                item.name, item.sku, when (item.icon) {
                    EditOrderItemIcon.Fabric -> "Kain"
                    EditOrderItemIcon.Cover -> "Cover"
                    EditOrderItemIcon.Shoe -> "Sepatu"
                    EditOrderItemIcon.Veil -> "Veil"
                    EditOrderItemIcon.Shirt -> "Kebaya"
                }, item.size, "", 1, editBox(item.boxId), "Belum ada foto"
            )
        }

        orders["WA-26041"] = SampleEditOrder.copy(
            items = SampleEditOrder.items.filter { it.alreadyValidated }
        )
        orders["WA-26042"] = SampleEditOrder.copy(
            orderId = "WA-26042",
            customerName = "Ayu & Fajar",
            phone = "",
            totalAmount = 5_000_000L,
            packageName = "Paket Resepsi",
            eventDate = sampleOrderDate(6),
            pickupDateTime = sampleOrderDate(5, 10),
            returnDateTime = sampleOrderDate(7, 17),
            items = SampleEditOrder.items.take(4).map { it.copy(alreadyValidated = true) }
        )
        orders["WA-26038"] = SampleEditOrder.copy(
            orderId = "WA-26038",
            customerName = "Dinda",
            phone = "",
            totalAmount = 4_500_000L,
            packageName = "Paket Sewa",
            eventDate = sampleOrderDate(-2),
            pickupDateTime = sampleOrderDate(-3),
            returnDateTime = sampleOrderDate(-1),
            items = SampleEditOrder.items.take(2)
        )
        payments["WA-26042"] = OrderConfirmationResult(
            "WA-26042", ConfirmationPaymentMethod.Deposit,
            2_000_000L, 3_000_000L, sampleOrderDate(1), sampleOrderDate(7)
        )
        payments["WA-26038"] = OrderConfirmationResult(
            "WA-26038", ConfirmationPaymentMethod.PaidInFull,
            4_500_000L, 0L, sampleOrderDate(-2), null
        )
    }

    /*
    |--------------------------------------------------------------------------
    | SINKRONISASI DATA DARI SERVER LARAVEL
    |--------------------------------------------------------------------------
    */

    suspend fun syncFromServer(authToken: String): Boolean = withContext(Dispatchers.IO) {
        if (authToken.isBlank()) {
            withContext(Dispatchers.Main) {
                lastSyncError = "Token autentikasi VPS kosong."
                serverConnected = false
                isSyncing = false
            }
            return@withContext false
        }

        withContext(Dispatchers.Main) {
            isSyncing = true
            lastSyncError = null
        }

        try {
            coroutineScope {
                val boxesDeferred = async { LaravelApiClient.fetchBoxes(authToken) }
                val invDeferred = async { LaravelApiClient.fetchInventory(authToken) }
                val ordersDeferred = async { LaravelApiClient.fetchOrders(authToken) }
                val paymentsDeferred = async { LaravelApiClient.fetchPayments(authToken) }
                val checklistsDeferred = async { LaravelApiClient.fetchChecklists(authToken, perPage = 100) }

                val boxesRes = boxesDeferred.await()
                val invRes = invDeferred.await()
                val ordersRes = ordersDeferred.await()
                val paymentsRes = paymentsDeferred.await()
                val checklistsRes = checklistsDeferred.await()

                val endpointErrors = buildList {
                    if (boxesRes is LaravelApiResult.Failure) add("Box: ${boxesRes.message}")
                    if (invRes is LaravelApiResult.Failure) add("Inventori: ${invRes.message}")
                    if (ordersRes is LaravelApiResult.Failure) add("Pesanan: ${ordersRes.message}")
                    if (checklistsRes is LaravelApiResult.Failure) add("Checklist: ${checklistsRes.message}")
                }

                val coreSuccess = boxesRes is LaravelApiResult.Success &&
                        ordersRes is LaravelApiResult.Success

                if (!coreSuccess && endpointErrors.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        lastSyncError = "Gagal sinkron VPS (${endpointErrors.joinToString(" | ")})"
                        isSyncing = false
                    }
                    if (boxesRes is LaravelApiResult.Failure &&
                        invRes is LaravelApiResult.Failure &&
                        ordersRes is LaravelApiResult.Failure
                    ) {
                        return@coroutineScope false
                    }
                }

                withContext(Dispatchers.Main) {
                    val skuToBoxCode = mutableMapOf<String, String>()
                    val skuToBoxLocation = mutableMapOf<String, String>()

                    // 1. Terapkan Boxes dari Server
                    if (boxesRes is LaravelApiResult.Success) {
                        boxes.clear()
                        remoteBoxIds.clear()
                        remoteBoxQrCodes.clear()
                        remoteBoxItemLines.clear()

                        boxesRes.data.forEach { rb ->
                            val code = rb.boxCode.trim().uppercase(Locale.ROOT)
                            remoteBoxIds[code] = rb.id
                            remoteBoxQrCodes[code] = rb.qrCode.trim().uppercase(Locale.ROOT)

                            rb.contents.forEach { line ->
                                val itemSku = line.sku.trim().uppercase(Locale.ROOT)
                                skuToBoxCode[itemSku] = code
                                skuToBoxLocation[itemSku] = rb.label
                                remoteBoxItemLines["$code|$itemSku"] = line
                            }

                            val summary = if (rb.contents.isEmpty()) {
                                "Box kosong"
                            } else {
                                "Isi: " + rb.contents.joinToString(", ") { "${it.name} (${it.quantity})" }
                            }

                            boxes[code] = BoxItem(
                                code = code,
                                name = rb.notes.ifBlank { rb.label },
                                location = rb.label,
                                itemCount = "${rb.contents.size} item",
                                contents = summary
                            )
                        }
                    }

                    // 2. Terapkan Inventory dari Server
                    if (invRes is LaravelApiResult.Success) {
                        inventory.clear()
                        remoteInventoryIds.clear()
                        remoteInventoryPrices.clear()

                        invRes.data.forEach { ri ->
                            val sku = ri.sku.trim().uppercase(Locale.ROOT)
                            remoteInventoryIds[sku] = ri.id
                            remoteInventoryPrices[sku] = ri.rentalPrice

                            val assignedBoxId = skuToBoxCode[sku].orEmpty()
                            val assignedBoxLoc = skuToBoxLocation[sku]
                                ?: boxes[assignedBoxId]?.location.orEmpty()

                            val descParts = ri.description.split("·").map { it.trim() }
                            val sizePart = descParts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "All Size"
                            val colorPart = descParts.getOrNull(1).orEmpty()

                            inventory[sku] = InventoryItemDraft(
                                name = ri.name,
                                sku = sku,
                                category = ri.category,
                                size = sizePart,
                                color = colorPart,
                                stock = ri.quantityAvailable,
                                box = InventoryEditBox(assignedBoxId, assignedBoxLoc),
                                photoName = formatRupiah(ri.rentalPrice)
                            )
                        }
                    }

                    // 3. Terapkan Checklists dari Server
                    val orderIdToCode = mutableMapOf<Int, String>()
                    if (ordersRes is LaravelApiResult.Success) {
                        ordersRes.data.forEach { ro ->
                            orderIdToCode[ro.id] = ro.orderCode.trim().uppercase(Locale.ROOT)
                        }
                    }
                    if (checklistsRes is LaravelApiResult.Success) {
                        checklists.clear()
                        checklistsRes.data.forEach { rc ->
                            val code = rc.orderCode.ifBlank { orderIdToCode[rc.orderId].orEmpty() }
                                .trim()
                                .uppercase(Locale.ROOT)
                            if (code.isNotBlank()) {
                                checklists["$code|${rc.type}"] = rc
                            }
                        }
                    }

                    // 4. Terapkan Orders & Payments dari Server
                    val paymentsByOrderId = mutableMapOf<Int, MutableList<RemotePayment>>()
                    if (paymentsRes is LaravelApiResult.Success) {
                        paymentsRes.data.forEach { rp ->
                            paymentsByOrderId.getOrPut(rp.orderId) { mutableListOf() }.add(rp)
                        }
                    }

                    if (ordersRes is LaravelApiResult.Success) {
                        orders.clear()
                        payments.clear()
                        remoteOrderIds.clear()
                        remoteOrderBackendStatus.clear()
                        remotePaymentIds.clear()

                        val templateLine = SampleEditOrder.items.firstOrNull()

                        ordersRes.data.forEach { ro ->
                            val code = ro.orderCode.trim().uppercase(Locale.ROOT)
                            remoteOrderIds[code] = ro.id
                            remoteOrderBackendStatus[code] = ro.status

                            val prepChecklist = checklists["$code|preparation"]
                            val checkedSkus = prepChecklist?.details
                                ?.filter { it.isChecked && it.checkedQuantity >= it.expectedQuantity }
                                ?.map { it.sku.trim().uppercase(Locale.ROOT) }
                                ?.toSet()
                                .orEmpty()

                            val validatedFlag = ro.status.lowercase(Locale.ROOT) !in setOf("draft", "preparing")

                            val mappedLines = ro.items.mapNotNull { line ->
                                val lineSku = line.sku.trim().uppercase(Locale.ROOT)
                                val invDraft = inventory.entries.firstOrNull {
                                    it.key.equals(lineSku, ignoreCase = true)
                                }?.value
                                val icon = mapCategoryToOrderIcon(invDraft?.category ?: "Gaun")
                                val boxId = invDraft?.box?.id.orEmpty()
                                val size = invDraft?.size ?: "All Size"

                                templateLine?.copy(
                                    sku = lineSku,
                                    name = line.name,
                                    size = size,
                                    boxId = boxId,
                                    icon = icon,
                                    alreadyValidated = validatedFlag || (lineSku in checkedSkus)
                                )
                            }

                            orders[code] = SampleEditOrder.copy(
                                orderId = code,
                                customerName = ro.customerName,
                                phone = ro.customerPhone,
                                totalAmount = ro.totalAmount.toLong(),
                                packageName = ro.eventType.ifBlank { "Paket Sewa" },
                                eventDate = parseLaravelIsoToMillis(ro.eventDate),
                                pickupDateTime = parseLaravelIsoToMillis(
                                    ro.pickupAt.ifBlank { ro.eventDate }
                                ),
                                returnDateTime = parseLaravelIsoToMillis(
                                    ro.returnDueAt.ifBlank { ro.eventDate }
                                ),
                                items = mappedLines
                            )

                            val orderPays = (ro.payments + paymentsByOrderId[ro.id].orEmpty())
                                .distinctBy { it.id }
                            val paidPays = orderPays.filter {
                                it.status.equals("paid", ignoreCase = true)
                            }

                            if (paidPays.isNotEmpty() || ro.paymentStatus in setOf("partial", "paid")) {
                                val received = paidPays.sumOf { it.amount }.toLong()
                                val totalLong = ro.totalAmount.toLong()
                                val remaining = (totalLong - received).coerceAtLeast(0L)
                                val isFull = remaining == 0L || ro.paymentStatus.equals("paid", ignoreCase = true)
                                val latestPay = paidPays.maxByOrNull { it.id } ?: orderPays.maxByOrNull { it.id }

                                if (latestPay != null) {
                                    remotePaymentIds[code] = latestPay.id
                                }

                                payments[code] = OrderConfirmationResult(
                                    orderId = code,
                                    paymentMethod = if (isFull) {
                                        ConfirmationPaymentMethod.PaidInFull
                                    } else {
                                        ConfirmationPaymentMethod.Deposit
                                    },
                                    amountReceived = received,
                                    remainingAmount = remaining,
                                    receivedDateMillis = parseLaravelIsoToMillis(latestPay?.paidAt),
                                    settlementDueDateMillis = if (isFull) null else parseLaravelIsoToMillis(ro.pickupAt)
                                )
                            }
                        }
                    }

                    if (checklistsRes is LaravelApiResult.Failure) {
                        lastSyncError = "Checklist: ${checklistsRes.message}"
                    }
                    serverConnected = coreSuccess
                    isSyncing = false
                }
                coreSuccess
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                lastSyncError = e.message ?: "Terjadi kesalahan sinkronisasi."
                serverConnected = false
                isSyncing = false
            }
            false
        }
    }

    /*
    |--------------------------------------------------------------------------
    | DATA & OPERASI EMPLOYEE (DASHBOARD, PESANAN, CHECKLIST, RETURN, BOX)
    |--------------------------------------------------------------------------
    */

    fun activePreparationOrders(): List<EditOrderData> {
        return orders.values.filter { order ->
            val st = remoteOrderBackendStatus[order.orderId.trim().uppercase(Locale.ROOT)]?.lowercase(Locale.ROOT)
            st in setOf("draft", "confirmed", "preparing", null)
        }.sortedBy { it.pickupDateTime }
    }

    fun activeReturnOrders(): List<EditOrderData> {
        return orders.values.filter { order ->
            val st = remoteOrderBackendStatus[order.orderId.trim().uppercase(Locale.ROOT)]?.lowercase(Locale.ROOT)
            st in setOf("ready", "ongoing") || (order.orderId in payments && st != "completed" && st != "cancelled")
        }.sortedBy { it.returnDateTime }
    }

    fun employeeOrderItems(): List<EmployeeOrderItem> {
        val relevant = orders.values.filter { order ->
            val st = remoteOrderBackendStatus[order.orderId.trim().uppercase(Locale.ROOT)]?.lowercase(Locale.ROOT)
            st !in setOf("completed", "cancelled")
        }.sortedByDescending { it.orderId }

        return relevant.map { order ->
            val code = order.orderId.trim().uppercase(Locale.ROOT)
            val checklist = checklists["$code|preparation"]
            val totalCount = checklist?.details?.size?.takeIf { it > 0 } ?: order.items.size
            val checkedCount = checklist?.details?.takeIf { it.isNotEmpty() }?.count { it.isChecked }
                ?: order.items.count { it.alreadyValidated }
            val hasWarning = checklist?.details?.any {
                (it.isChecked && it.checkedQuantity < it.expectedQuantity) ||
                        (!it.isChecked && it.notes.isNotBlank())
            } == true

            val filter = when {
                hasWarning -> OrderFilter.RECHECK
                checkedCount > 0 -> OrderFilter.CHECKED
                else -> OrderFilter.NEW
            }
            val progress = if (totalCount > 0) checkedCount.toFloat() / totalCount.toFloat() else 0f

            EmployeeOrderItem(
                id = code,
                customer = order.customerName,
                orderCode = "#$code",
                category = order.packageName.ifBlank { "Sewa" },
                pickupDate = "Ambil " + formatOrderDate(order.pickupDateTime, "d MMM"),
                status = filter,
                itemCount = totalCount,
                checkedCount = checkedCount,
                progress = progress,
                warning = if (hasWarning) "Ada barang belum tersedia, perlu dicek ulang" else null
            )
        }
    }

    fun employeeDashboardState(employeeName: String): EmployeeDashboardUiState {
        val prepOrders = activePreparationOrders()
        val returnOrders = activeReturnOrders()
        val currentOrder = prepOrders.firstOrNull() ?: orders.values.firstOrNull()
        val code = currentOrder?.orderId?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val checklist = checklists["$code|preparation"]

        val totalItems = checklist?.details?.size?.takeIf { it > 0 } ?: currentOrder?.items?.size ?: 0
        val checkedItems = checklist?.details?.takeIf { it.isNotEmpty() }?.count { it.isChecked }
            ?: currentOrder?.items?.count { it.alreadyValidated } ?: 0
        val progress = if (totalItems > 0) checkedItems.toFloat() / totalItems.toFloat() else 0f

        val nextDetail = checklist?.details?.firstOrNull { !it.isChecked }
        val nextLine = currentOrder?.items?.firstOrNull { !it.alreadyValidated } ?: currentOrder?.items?.firstOrNull()
        val nextSku = (nextDetail?.sku ?: nextLine?.sku).orEmpty().trim().uppercase(Locale.ROOT)
        val invInfo = inventory.entries.firstOrNull { it.key.equals(nextSku, ignoreCase = true) }?.value

        val firstReturn = returnOrders.firstOrNull()

        return EmployeeDashboardUiState(
            employeeName = employeeName,
            dateLabel = "EMPLOYEE · " + formatOrderDate(System.currentTimeMillis(), "EEEE, d MMMM")
                .uppercase(Locale("id", "ID")),
            preparationCount = prepOrders.size,
            returnCount = returnOrders.size,
            currentOrderCode = if (code.isNotBlank()) "#$code" else "-",
            customerName = currentOrder?.customerName ?: "Tidak ada pesanan aktif",
            pickupInfo = currentOrder?.let {
                "Ambil " + formatOrderDate(it.pickupDateTime, "d MMM, HH.mm")
            } ?: "-",
            orderStatus = if (checkedItems >= totalItems && totalItems > 0) {
                "Siap dikirim"
            } else {
                "Sedang diperiksa"
            },
            progress = progress,
            checkedItemsLabel = "$checkedItems dari $totalItems barang diperiksa · $employeeName",
            nextItemName = nextDetail?.description ?: nextLine?.name ?: "Semua barang diperiksa",
            nextItemCode = nextSku.ifBlank { "-" },
            nextItemSize = invInfo?.size ?: nextLine?.size ?: "-",
            nextItemBox = invInfo?.box?.id?.ifBlank { "-" } ?: nextLine?.boxId?.ifBlank { "-" } ?: "-",
            returnTitle = firstReturn?.let { "Pengembalian ${it.customerName}" }
                ?: "Tidak ada jadwal pengembalian",
            returnSubtitle = firstReturn?.let {
                "#${it.orderId} · kembali " + formatOrderDate(it.returnDateTime, "d MMM · HH.mm")
            } ?: "Semua barang sewa sudah kembali",
            hasUnreadNotification = notices.isNotEmpty() || prepOrders.isNotEmpty()
        )
    }

    fun employeeBoxDetail(boxCode: String): DetailBoxEmployeeUi {
        val code = boxCode.trim().uppercase(Locale.ROOT)
        val box = boxes[code]
        val boxContents = contents(code)

        if (box == null && boxContents.isEmpty()) {
            return DetailBoxEmployeeUi(
                id = code.ifBlank { "-" },
                category = "Box tidak ditemukan",
                location = "Belum terdaftar di server",
                items = emptyList()
            )
        }

        val palette = listOf(
            Color(0xFFDFF3EF) to Color(0xFF1E9E8F),
            Color(0xFFFBF0D2) to Color(0xFFB7791F),
            Color(0xFFECE7FB) to Color(0xFF7B61D9),
            Color(0xFFFDE8DE) to Color(0xFFE8704A),
            Color(0xFFFBE4E7) to Color(0xFFD64B5E)
        )

        val itemsUi = boxContents.mapIndexed { idx, item ->
            val (bg, fg) = palette[idx % palette.size]
            val activeOrder = orders.values.firstOrNull { ord ->
                ord.items.any { it.sku.equals(item.sku, ignoreCase = true) }
            }
            DetailBoxItemUi(
                name = item.name,
                sku = item.sku,
                size = item.size.ifBlank { "All size" },
                iconBackground = bg,
                iconColor = fg,
                orderInfo = activeOrder?.let { "Ada di pesanan #${it.orderId}" }
            )
        }

        return DetailBoxEmployeeUi(
            id = code,
            category = box?.name?.ifBlank { "Penyimpanan Atelier" } ?: "Penyimpanan Atelier",
            location = box?.location?.ifBlank { "Rak Utama" } ?: "Rak Utama",
            items = itemsUi
        )
    }

    suspend fun ensureOrderChecklistRemote(
        authToken: String?,
        orderCode: String,
        type: String
    ): RemoteChecklist? {
        val code = orderCode.trim().uppercase(Locale.ROOT)
        val cacheKey = "$code|$type"
        val cached = checklists[cacheKey]
        if (cached != null && cached.details.isNotEmpty()) {
            return cached
        }

        if (authToken.isNullOrBlank()) return cached
        val serverOrderId = remoteOrderIds[code] ?: return cached

        val res = withContext(Dispatchers.IO) {
            LaravelApiClient.getOrCreateOrderChecklist(
                authToken = authToken,
                orderId = serverOrderId,
                type = type
            )
        }
        return if (res is LaravelApiResult.Success) {
            checklists[cacheKey] = res.data
            if (res.data.details.isEmpty()) {
                syncFromServer(authToken)
                checklists[cacheKey]
            } else {
                res.data
            }
        } else {
            cached
        }
    }

    fun preparationProductsForOrder(orderCode: String): List<ChecklistProduct> {
        val code = orderCode.trim().uppercase(Locale.ROOT)
        val checklist = checklists["$code|preparation"]
        if (checklist != null && checklist.details.isNotEmpty()) {
            return checklist.details.map { detail ->
                val sku = detail.sku.trim().uppercase(Locale.ROOT)
                val inv = inventory.entries.firstOrNull { it.key.equals(sku, ignoreCase = true) }?.value
                val resolvedBoxId = inv?.box?.id?.takeIf { it.isNotBlank() } ?: "-"
                val answer = when {
                    detail.isChecked && detail.checkedQuantity >= detail.expectedQuantity -> ProductAnswer.AVAILABLE
                    detail.isChecked || detail.notes.isNotBlank() -> ProductAnswer.UNAVAILABLE
                    else -> ProductAnswer.UNANSWERED
                }
                ChecklistProduct(
                    id = detail.id.toString(),
                    name = detail.description.ifBlank { inv?.name ?: sku },
                    sku = sku,
                    size = "Butuh ${detail.expectedQuantity} unit",
                    boxId = resolvedBoxId,
                    answer = answer,
                    note = detail.notes.takeIf { it.isNotBlank() }
                )
            }
        }

        // Jangan menggunakan ID contoh untuk operasi server.
        return emptyList()
    }

    fun returnItemsForOrder(orderCode: String): List<ReturnItemUi> {
        val code = orderCode.trim().uppercase(Locale.ROOT)
        val checklist = checklists["$code|return"]
        if (checklist != null && checklist.details.isNotEmpty()) {
            return checklist.details.map { detail ->
                val sku = detail.sku.trim().uppercase(Locale.ROOT)
                val inv = inventory.entries.firstOrNull { it.key.equals(sku, ignoreCase = true) }?.value
                val upperNote = detail.notes.uppercase(Locale.ROOT)
                val condition = when {
                    "HILANG" in upperNote || (!detail.isChecked && detail.notes.isNotBlank()) -> ReturnCondition.MISSING
                    "RUSAK" in upperNote -> ReturnCondition.DAMAGED
                    detail.isChecked -> ReturnCondition.GOOD
                    else -> ReturnCondition.PENDING
                }
                ReturnItemUi(
                    id = detail.id.toString(),
                    name = detail.description,
                    sku = sku,
                    variant = inv?.size ?: "All size",
                    boxId = inv?.box?.id?.ifBlank { "-" } ?: "-",
                    icon = if ("MAHKOTA" in detail.description.uppercase(Locale.ROOT) ||
                        "TIARA" in detail.description.uppercase(Locale.ROOT)
                    ) ReturnItemIcon.CROWN else ReturnItemIcon.SHIRT,
                    condition = condition,
                    note = detail.notes.takeIf { it.isNotBlank() }
                )
            }
        }

        val order = orders.entries.firstOrNull { it.key.equals(code, ignoreCase = true) }?.value
            ?: return emptyList()

        return order.items.mapIndexed { index, item ->
            val sku = item.sku.trim().uppercase(Locale.ROOT)
            val inv = inventory.entries.firstOrNull { it.key.equals(sku, ignoreCase = true) }?.value
            ReturnItemUi(
                id = (index + 1).toString(),
                name = item.name,
                sku = sku,
                variant = item.size.ifBlank { inv?.size ?: "All size" },
                boxId = item.boxId.ifBlank { inv?.box?.id ?: "-" },
                icon = if (item.icon == EditOrderItemIcon.Veil) ReturnItemIcon.CROWN else ReturnItemIcon.SHIRT,
                condition = ReturnCondition.PENDING
            )
        }
    }

    // Jawaban disimpan berurutan saat tombol Kirim ditekan.
    // Tidak ada request paralel ketika pegawai memilih Ada/Tidak ada.
    suspend fun completePreparationRemote(
        authToken: String?,
        orderCode: String,
        products: List<ChecklistProduct>
    ): Pair<Boolean, String> {
        if (authToken.isNullOrBlank()) return false to "Sesi login tidak tersedia."
        val code = orderCode.trim().uppercase(Locale.ROOT)
        val key = "$code|preparation"
        val checklist = checklists[key] ?: return false to "Checklist belum dimuat."
        if (checklist.status == "completed") return false to "Checklist sudah selesai."
        if (products.isEmpty() || products.any { it.answer == ProductAnswer.UNANSWERED }) {
            return false to "Jawab seluruh barang terlebih dahulu."
        }
        val byId = products.associateBy { it.id }
        if (products.size != checklist.details.size ||
            byId.keys != checklist.details.map { it.id.toString() }.toSet()) {
            return false to "Daftar barang berubah. Buka kembali checklist."
        }
        val result = withContext(Dispatchers.IO) {
            for (detail in checklist.details) {
                val product = byId.getValue(detail.id.toString())
                val available = product.answer == ProductAnswer.AVAILABLE
                val saved = LaravelApiClient.updateChecklistDetail(
                    authToken = authToken,
                    checklistId = checklist.id,
                    detailId = detail.id,
                    checkedQuantity = if (available) detail.expectedQuantity else 0,
                    isChecked = true,
                    notes = if (available) "" else product.note ?: "Jumlah barang tidak mencukupi."
                )
                if (saved is LaravelApiResult.Failure) return@withContext saved
            }
            LaravelApiClient.completeChecklist(authToken, checklist.id)
        }
        return when (result) {
            is LaravelApiResult.Failure -> false to result.message
            is LaravelApiResult.Success -> {
                checklists[key] = result.data
                syncFromServer(authToken)
                true to "Checklist berhasil dikirim ke Owner."
            }
        }
    }

    suspend fun updateReturnItemRemote(
        authToken: String?,
        orderCode: String,
        itemId: String,
        conditionName: String,
        note: String?
    ) {
        val code = orderCode.trim().uppercase(Locale.ROOT)
        val checklist = checklists["$code|return"] ?: return
        val detailId = itemId.toIntOrNull() ?: return
        val detail = checklist.details.firstOrNull { it.id == detailId } ?: return

        val (isChecked, qty, formattedNote) = when (conditionName) {
            ReturnCondition.GOOD.name -> Triple(true, detail.expectedQuantity, "Kondisi baik")
            ReturnCondition.DAMAGED.name -> Triple(
                true,
                detail.expectedQuantity,
                "RUSAK: ${note ?: "Terdapat kerusakan"}"
            )
            ReturnCondition.MISSING.name -> Triple(false, 0, "HILANG: Barang tidak kembali")
            else -> Triple(false, 0, "")
        }

        val updatedDetails = checklist.details.map {
            if (it.id == detailId) {
                it.copy(
                    checkedQuantity = qty,
                    isChecked = isChecked,
                    notes = formattedNote
                )
            } else it
        }
        checklists["$code|return"] = checklist.copy(details = updatedDetails)

        if (authToken.isNullOrBlank()) return
        withContext(Dispatchers.IO) {
            LaravelApiClient.updateChecklistDetail(
                authToken = authToken,
                checklistId = checklist.id,
                detailId = detailId,
                checkedQuantity = qty,
                isChecked = isChecked,
                notes = formattedNote
            )
        }
    }

    suspend fun completeReturnRemote(
        authToken: String?,
        orderCode: String,
        results: List<ReturnItemResult>
    ): Pair<Boolean, String> {
        val code = orderCode.trim().uppercase(Locale.ROOT)
        remoteOrderBackendStatus[code] = "completed"
        notify("Pengembalian selesai", "$code · ${results.size} barang diperiksa")

        if (authToken.isNullOrBlank()) {
            return true to "Pemeriksaan pengembalian disimpan secara lokal."
        }

        val checklist = checklists["$code|return"]
        val serverOrderId = remoteOrderIds[code]

        withContext(Dispatchers.IO) {
            if (checklist != null) {
                LaravelApiClient.completeChecklist(authToken, checklist.id)
            }
            if (serverOrderId != null) {
                LaravelApiClient.updateOrder(
                    authToken = authToken,
                    orderId = serverOrderId,
                    status = "completed"
                )
            }
        }
        syncFromServer(authToken)
        return true to "Pengembalian barang berhasil diselesaikan."
    }

    /*
    |--------------------------------------------------------------------------
    | OPERASI CRUD OWNER KE SERVER LARAVEL (HANYA COMMIT JIKA SERVER SUKSES)
    |--------------------------------------------------------------------------
    */

    suspend fun saveItemRemote(
        authToken: String?,
        originalSku: String?,
        item: InventoryItemDraft
    ): Pair<Boolean, String> {
        if (authToken.isNullOrBlank()) {
            val localOk = saveItem(originalSku, item)
            return if (localOk) true to "Perubahan disimpan secara lokal."
            else false to "SKU sudah dipakai atau masih terhubung dengan pesanan."
        }

        val normalizedSku = item.sku.trim().uppercase(Locale.ROOT)
        val oldNormalizedSku = originalSku?.trim()?.uppercase(Locale.ROOT)
        val existingId = oldNormalizedSku?.let { remoteInventoryIds[it] } ?: remoteInventoryIds[normalizedSku]
        val desc = listOf(item.size, item.color).filter { it.isNotBlank() }.joinToString(" · ")
        val parsedPrice = parseRupiahInput(item.photoName)
            .takeIf { it > 0.0 }
            ?: remoteInventoryPrices[normalizedSku]
            ?: 250000.0

        val result = withContext(Dispatchers.IO) {
            if (existingId != null) {
                LaravelApiClient.updateInventoryItem(
                    authToken = authToken,
                    id = existingId,
                    sku = normalizedSku,
                    name = item.name.trim(),
                    category = item.category.trim().ifBlank { "Gaun" },
                    description = desc.ifBlank { null },
                    quantityTotal = item.stock.coerceAtLeast(1),
                    quantityAvailable = item.stock.coerceAtLeast(0),
                    rentalPrice = parsedPrice
                )
            } else {
                LaravelApiClient.createInventoryItem(
                    authToken = authToken,
                    sku = normalizedSku,
                    name = item.name.trim(),
                    category = item.category.trim().ifBlank { "Gaun" },
                    description = desc.ifBlank { null },
                    quantityTotal = item.stock.coerceAtLeast(1),
                    quantityAvailable = item.stock.coerceAtLeast(0),
                    rentalPrice = parsedPrice
                )
            }
        }

        return when (result) {
            is LaravelApiResult.Success -> {
                saveItem(originalSku, item)
                val savedInv = result.data
                remoteInventoryIds[normalizedSku] = savedInv.id
                remoteInventoryPrices[normalizedSku] = savedInv.rentalPrice

                val targetBoxCode = item.box.id.trim().uppercase(Locale.ROOT)
                val targetBoxId = remoteBoxIds[targetBoxCode]
                if (targetBoxId != null) {
                    withContext(Dispatchers.IO) {
                        remoteBoxItemLines.entries
                            .filter { it.key.endsWith("|$normalizedSku") && !it.key.startsWith("$targetBoxCode|") }
                            .forEach { (_, line) ->
                                LaravelApiClient.removeItemFromBox(authToken, line.boxId, line.boxItemId)
                            }
                        if (!remoteBoxItemLines.containsKey("$targetBoxCode|$normalizedSku")) {
                            LaravelApiClient.addItemToBox(
                                authToken = authToken,
                                boxId = targetBoxId,
                                inventoryItemId = savedInv.id,
                                quantity = item.stock.coerceAtLeast(1)
                            )
                        }
                    }
                }

                syncFromServer(authToken)
                true to result.message
            }
            is LaravelApiResult.Failure -> {
                false to "Gagal simpan ke server VPS: ${result.message}"
            }
        }
    }

    suspend fun addBoxRemote(
        authToken: String?,
        boxCode: String,
        label: String,
        location: String
    ): Pair<Boolean, String> {
        val code = boxCode.trim().uppercase(Locale.ROOT)
        if (authToken.isNullOrBlank()) {
            boxes[code] = BoxItem(code, label.trim(), location.trim(), "0 item", "Box kosong")
            notify("Box ditambahkan", code)
            return true to "Box disimpan secara lokal."
        }

        val res = withContext(Dispatchers.IO) {
            LaravelApiClient.createBox(
                authToken = authToken,
                boxCode = code,
                label = location.trim().ifBlank { label.trim() },
                notes = label.trim(),
                status = "active"
            )
        }

        return when (res) {
            is LaravelApiResult.Success -> {
                boxes[code] = BoxItem(code, label.trim(), location.trim(), "0 item", "Box kosong")
                remoteBoxIds[code] = res.data.id
                notify("Box ditambahkan", code)
                syncFromServer(authToken)
                true to res.message
            }
            is LaravelApiResult.Failure -> {
                false to "Gagal menyimpan box ke server VPS: ${res.message}"
            }
        }
    }

    suspend fun saveOrderRemote(
        authToken: String?,
        existing: EditOrderData?,
        order: EditOrderData
    ): Pair<Boolean, String> {
        if (authToken.isNullOrBlank()) {
            orders[order.orderId] = order
            return true to "Pesanan disimpan secara lokal."
        }

        val mappedItems = order.items.mapNotNull { line ->
            val invId = remoteInventoryIds[line.sku.trim().uppercase(Locale.ROOT)] ?: return@mapNotNull null
            val price = remoteInventoryPrices[line.sku.trim().uppercase(Locale.ROOT)]
            Triple(invId, 1, price)
        }

        if (mappedItems.isEmpty()) {
            return false to "Item pesanan belum terdaftar di katalog server VPS. Tambahkan item ke inventori terlebih dahulu."
        }

        val res = withContext(Dispatchers.IO) {
            val custRes = LaravelApiClient.resolveOrCreateCustomer(
                authToken = authToken,
                customerName = order.customerName,
                phone = order.phone
            )
            if (custRes !is LaravelApiResult.Success) {
                return@withContext LaravelApiResult.Failure(
                    (custRes as? LaravelApiResult.Failure)?.message ?: "Gagal menyimpan data pelanggan."
                )
            }

            val existingServerId = existing?.orderId?.let { remoteOrderIds[it.trim().uppercase(Locale.ROOT)] }
            if (existingServerId != null) {
                LaravelApiClient.updateOrder(
                    authToken = authToken,
                    orderId = existingServerId,
                    customerId = custRes.data.id,
                    eventDate = formatMillisToLaravelDate(order.eventDate),
                    eventType = order.packageName.ifBlank { order.type.label },
                    pickupAt = formatMillisToLaravelDateTime(order.pickupDateTime),
                    returnDueAt = formatMillisToLaravelDateTime(order.returnDateTime),
                    items = mappedItems
                )
            } else {
                LaravelApiClient.createOrder(
                    authToken = authToken,
                    customerId = custRes.data.id,
                    eventDate = formatMillisToLaravelDate(order.eventDate),
                    eventType = order.packageName.ifBlank { order.type.label },
                    eventLocation = null,
                    pickupAt = formatMillisToLaravelDateTime(order.pickupDateTime),
                    returnDueAt = formatMillisToLaravelDateTime(order.returnDateTime),
                    notes = null,
                    items = mappedItems
                )
            }
        }

        return when (res) {
            is LaravelApiResult.Success -> {
                syncFromServer(authToken)
                true to res.message
            }
            is LaravelApiResult.Failure -> {
                false to "Gagal menyimpan pesanan ke server VPS: ${res.message}"
            }
        }
    }

    suspend fun confirmOrderPaymentRemote(
        authToken: String?,
        orderCode: String,
        confirmation: OrderConfirmationResult
    ): Pair<Boolean, String> {
        if (authToken.isNullOrBlank()) {
            payments[orderCode] = confirmation
            notify("Pesanan terkonfirmasi", "$orderCode · ${confirmation.paymentMethod.label}")
            return true to "Konfirmasi disimpan secara lokal."
        }

        val serverOrderId = remoteOrderIds[orderCode.trim().uppercase(Locale.ROOT)]
            ?: return false to "ID pesanan di server tidak ditemukan."

        val paymentType = if (confirmation.remainingAmount == 0L) "full" else "dp"

        val res = withContext(Dispatchers.IO) {
            val verification = LaravelApiClient.fetchChecklists(authToken, orderId = serverOrderId, type = "preparation")
            if (verification is LaravelApiResult.Failure) return@withContext verification
            val prep = (verification as? LaravelApiResult.Success)?.data?.firstOrNull()
            if (prep == null || prep.status != "completed" || prep.details.isEmpty() ||
                prep.details.any { !it.isChecked || it.checkedQuantity < it.expectedQuantity }) {
                return@withContext LaravelApiResult.Failure("Checklist belum selesai atau jumlah barang belum mencukupi.")
            }
            val confirmed = LaravelApiClient.updateOrder(
                authToken = authToken,
                orderId = serverOrderId,
                status = "confirmed"
            )
            if (confirmed is LaravelApiResult.Failure) return@withContext confirmed
            LaravelApiClient.createPayment(
                authToken = authToken,
                orderId = serverOrderId,
                amount = confirmation.amountReceived.toDouble(),
                paymentType = paymentType,
                method = "Transfer Bank",
                status = "paid"
            )
        }

        return when (res) {
            is LaravelApiResult.Success -> {
                payments[orderCode] = confirmation
                notify("Pesanan terkonfirmasi", "$orderCode · ${confirmation.paymentMethod.label}")
                syncFromServer(authToken)
                true to res.message
            }
            is LaravelApiResult.Failure -> {
                false to "Gagal konfirmasi pembayaran ke VPS: ${res.message}"
            }
        }
    }

    suspend fun settlePaymentRemote(
        authToken: String?,
        orderCode: String
    ): Pair<Boolean, String> {
        val payment = payments[orderCode] ?: return false to "Data pembayaran tidak ditemukan."
        val remaining = payment.remainingAmount
        if (remaining <= 0L) return false to "Tagihan sudah lunas."

        if (authToken.isNullOrBlank()) {
            payments[orderCode] = payment.copy(
                paymentMethod = ConfirmationPaymentMethod.PaidInFull,
                amountReceived = payment.amountReceived + remaining,
                remainingAmount = 0L,
                receivedDateMillis = System.currentTimeMillis(),
                settlementDueDateMillis = null
            )
            notify("Pelunasan dicatat", orderCode)
            return true to "Pelunasan disimpan secara lokal."
        }

        val serverOrderId = remoteOrderIds[orderCode.trim().uppercase(Locale.ROOT)]
            ?: return false to "ID pesanan di server tidak ditemukan."

        val res = withContext(Dispatchers.IO) {
            LaravelApiClient.createPayment(
                authToken = authToken,
                orderId = serverOrderId,
                amount = remaining.toDouble(),
                paymentType = "settlement",
                method = "Transfer Bank",
                status = "paid"
            )
        }

        return when (res) {
            is LaravelApiResult.Success -> {
                notify("Pelunasan dicatat", orderCode)
                syncFromServer(authToken)
                true to res.message
            }
            is LaravelApiResult.Failure -> {
                false to "Gagal mencatat pelunasan ke VPS: ${res.message}"
            }
        }
    }

    suspend fun scanBoxRemote(
        authToken: String?,
        qrOrCode: String
    ): String? {
        val normalized = qrOrCode.trim().uppercase(Locale.ROOT)
        if (boxes.containsKey(normalized)) return normalized
        remoteBoxQrCodes.entries.firstOrNull { it.value == normalized }?.let { return it.key }

        if (authToken.isNullOrBlank()) return null

        val res = withContext(Dispatchers.IO) {
            LaravelApiClient.scanBoxByQr(authToken, normalized)
        }
        return if (res is LaravelApiResult.Success) {
            val foundCode = res.data.boxCode.trim().uppercase(Locale.ROOT)
            syncFromServer(authToken)
            foundCode
        } else {
            null
        }
    }

    /*
    |--------------------------------------------------------------------------
    | HELPER LOKAL & MAPPING STATUS
    |--------------------------------------------------------------------------
    */

    private fun mapCategoryToOrderIcon(category: String): EditOrderItemIcon {
        val cat = category.lowercase(Locale.ROOT)
        return when {
            "sepatu" in cat || "shoe" in cat -> EditOrderItemIcon.Shoe
            "veil" in cat || "mahkota" in cat || "aksesoris" in cat -> EditOrderItemIcon.Veil
            "kebaya" in cat || "jas" in cat || "beskap" in cat -> EditOrderItemIcon.Shirt
            "cover" in cat -> EditOrderItemIcon.Cover
            else -> EditOrderItemIcon.Fabric
        }
    }

    fun editBox(id: String): InventoryEditBox =
        InventoryEditBox(id, boxes[id]?.location.orEmpty())

    fun contents(id: String) = inventory.values.filter { it.box.id == id }.sortedBy { it.sku }

    fun saveItem(originalSku: String?, item: InventoryItemDraft): Boolean {
        val match = inventory.keys.firstOrNull { it.equals(item.sku, ignoreCase = true) }
        if (match != null && match != originalSku) return false
        val old = originalSku?.let { inventory[it] }
        if (originalSku != null && item.sku != originalSku &&
            orders.values.any { order -> order.items.any { it.sku == originalSku } }
        ) return false
        val history = old?.let { itemHistory[it.sku] }.orEmpty()
        if (old != null && old.box.id != item.box.id) {
            itemHistory[item.sku] = listOf("Dari ${old.box.id} ke ${item.box.id}") + history
            notify("Barang dipindah", "${item.name} · ${old.box.id} → ${item.box.id}")
        } else if (history.isNotEmpty()) {
            itemHistory[item.sku] = history
        }
        if (originalSku != null && originalSku != item.sku) {
            inventory.remove(originalSku)
            itemHistory.remove(originalSku)
        }
        inventory[item.sku] = item
        return true
    }

    fun notify(title: String, detail: String) {
        notices.add(0, WorkspaceNotice(title, detail))
    }

    fun status(order: EditOrderData): String {
        val backendStatus = remoteOrderBackendStatus[order.orderId.trim().uppercase(Locale.ROOT)]
        if (!backendStatus.isNullOrBlank()) {
            val payment = payments[order.orderId]
            return when (backendStatus.lowercase(Locale.ROOT)) {
                "draft" -> {
                    val prep = checklists["${order.orderId.trim().uppercase(Locale.ROOT)}|preparation"]
                    when {
                        prep?.status == "completed" && prep.details.isNotEmpty() &&
                                prep.details.all { it.isChecked && it.checkedQuantity >= it.expectedQuantity } -> "Menunggu konfirmasi"
                        prep?.status == "completed" -> "Perlu cek ulang"
                        prep?.details?.any { it.isChecked } == true -> "Sedang diperiksa"
                        else -> "Menunggu persiapan"
                    }
                }
                "confirmed" -> if (payment != null && payment.remainingAmount == 0L) {
                    "Terkonfirmasi (Lunas)"
                } else {
                    "Terkonfirmasi (DP)"
                }
                "preparing" -> "Menunggu persiapan"
                "ready" -> "Siap diambil"
                "ongoing" -> "Disewa"
                "completed" -> "Selesai"
                "cancelled" -> "Dibatalkan"
                else -> mapLaravelOrderStatusToUi(backendStatus)
            }
        }

        val payment = payments[order.orderId]
        return when {
            order.items.isNotEmpty() && order.items.none { it.alreadyValidated } -> "Menunggu persiapan"
            order.items.any { !it.alreadyValidated } -> "Sedang diperiksa"
            payment != null && payment.remainingAmount == 0L -> "Terkonfirmasi (Lunas)"
            payment != null -> "Terkonfirmasi (DP)"
            else -> "Menunggu konfirmasi"
        }
    }

    fun total(orderId: String): Long = orders[orderId]?.totalAmount ?: 0L
}

internal fun workspaceMoney(amount: Long): String =
    "Rp" + NumberFormat.getIntegerInstance(Locale("id", "ID")).format(amount)