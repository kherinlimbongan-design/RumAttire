package com.example.rumattire

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rumattire.ui.theme.Typography

private object NotificationColors {
    val background = Color(0xFFF4EFE7)
    val ink = Color(0xFF2E211B)
    val body = Color(0xFF6B5B4F)
    val muted = Color(0xFF77665A)
    val border = Color(0xFFE4DACB)
    val unreadBorder = Color(0xFFCDB8A5)
    val divider = Color(0xFFE9E2D8)
    val orange = Color(0xFFE8714A)
    val orangeDark = Color(0xFFAB4323)
    val teal = Color(0xFF17756A)
    val tealBg = Color(0xFFD8F0EA)
    val redBg = Color(0xFFFCE5DB)
    val gold = Color(0xFF8A6410)
    val goldBg = Color(0xFFFBF1D3)
    val blue = Color(0xFF2557B5)
    val blueBg = Color(0xFFE3ECFC)
    val navSurface = Color(0xFFFBF8F2)
    val navBorder = Color(0xFFE6DACA)
    val navActive = Color(0xFF4A3328)
    val navActiveBackground = Color(0xFFEADFCF)
}

enum class EmployeeNotificationCategory { ORDER, RETURN, STATUS }

enum class EmployeeNotificationType { NEW_ORDER, ORDER_EDITED, RETURN_REMINDER, ORDER_CONFIRMED }

enum class EmployeeNotificationGroup { TODAY, YESTERDAY }

enum class EmployeeNotificationAction {
    OPEN_CHECKLIST,
    RECHECK_ITEMS,
    START_RETURN_INSPECTION,
    VIEW_ORDER
}

enum class EmployeeBottomDestination { TUGAS, PESANAN, SCAN, NOTIFIKASI, LAINNYA }

data class EmployeeNotification(
    val id: String,
    val title: String,
    val description: String,
    val time: String,
    val category: EmployeeNotificationCategory,
    val type: EmployeeNotificationType,
    val group: EmployeeNotificationGroup,
    val actionLabel: String,
    val action: EmployeeNotificationAction,
    val isUnread: Boolean
)

private enum class NotificationFilter(val label: String) {
    ALL("Semua"),
    UNREAD("Belum dibaca"),
    ORDER("Pesanan"),
    RETURN("Pengembalian"),
    STATUS("Status");

    fun matches(notification: EmployeeNotification): Boolean = when (this) {
        ALL -> true
        UNREAD -> notification.isUnread
        ORDER -> notification.category == EmployeeNotificationCategory.ORDER
        RETURN -> notification.category == EmployeeNotificationCategory.RETURN
        STATUS -> notification.category == EmployeeNotificationCategory.STATUS
    }
}

private fun sampleNotifications() = listOf(
    EmployeeNotification(
        id = "NOTIF-001",
        title = "Pesanan baru dari owner",
        description = "Salsa Amelia · #WA-26047 · Aksesori. " +
                "3 barang perlu disiapkan, ambil 8 Nov.",
        time = "09.30",
        category = EmployeeNotificationCategory.ORDER,
        type = EmployeeNotificationType.NEW_ORDER,
        group = EmployeeNotificationGroup.TODAY,
        actionLabel = "Buka checklist",
        action = EmployeeNotificationAction.OPEN_CHECKLIST,
        isUnread = true
    ),
    EmployeeNotification(
        id = "NOTIF-002",
        title = "Pesanan diedit, cek ulang",
        description = "Dinda Pratama · #WA-26044. Owner " +
                "mengubah 1 barang, validasi ulang.",
        time = "09.12",
        category = EmployeeNotificationCategory.ORDER,
        type = EmployeeNotificationType.ORDER_EDITED,
        group = EmployeeNotificationGroup.TODAY,
        actionLabel = "Cek ulang barang",
        action = EmployeeNotificationAction.RECHECK_ITEMS,
        isUnread = true
    ),
    EmployeeNotification(
        id = "NOTIF-003",
        title = "Pengingat pengembalian",
        description = "Dinda & Arif · #WA-26038 kembali hari ini, " +
                "paling lambat 17.00 WIB. Periksa 4 barang.",
        time = "08.45",
        category = EmployeeNotificationCategory.RETURN,
        type = EmployeeNotificationType.RETURN_REMINDER,
        group = EmployeeNotificationGroup.TODAY,
        actionLabel = "Mulai pemeriksaan",
        action = EmployeeNotificationAction.START_RETURN_INSPECTION,
        isUnread = true
    ),
    EmployeeNotification(
        id = "NOTIF-004",
        title = "Pesanan dikonfirmasi",
        description = "Ayu & Fajar · #WA-26042. Owner sudah " +
                "mengonfirmasi, barang siap diambil.",
        time = "16.40",
        category = EmployeeNotificationCategory.STATUS,
        type = EmployeeNotificationType.ORDER_CONFIRMED,
        group = EmployeeNotificationGroup.YESTERDAY,
        actionLabel = "Lihat pesanan",
        action = EmployeeNotificationAction.VIEW_ORDER,
        isUnread = false
    ),
    EmployeeNotification(
        id = "NOTIF-005",
        title = "Pesanan baru dari owner",
        description = "Nadia & Rizky · #WA-26041 · Sewa. " +
                "4 barang perlu disiapkan, ambil 4 Nov.",
        time = "14.20",
        category = EmployeeNotificationCategory.ORDER,
        type = EmployeeNotificationType.NEW_ORDER,
        group = EmployeeNotificationGroup.YESTERDAY,
        actionLabel = "Buka checklist",
        action = EmployeeNotificationAction.OPEN_CHECKLIST,
        isUnread = false
    )
)

@Composable
fun NotificationsEmployeeScreen(
    modifier: Modifier = Modifier,
    showMockStatusBar: Boolean = false,
    showMockHomeIndicator: Boolean = false,
    onMarkAllRead: () -> Unit = {},
    onNotificationClick: (EmployeeNotification) -> Unit = {},
    onNotificationAction: (EmployeeNotification) -> Unit = {},
    onBottomNavigationClick: (EmployeeBottomDestination) -> Unit = {}
) {
    var notifications by remember { mutableStateOf(sampleNotifications()) }
    var selectedFilter by remember { mutableStateOf(NotificationFilter.ALL) }

    val unreadCount = notifications.count { it.isUnread }
    val visibleNotifications = notifications.filter { selectedFilter.matches(it) }
    val groupedNotifications = visibleNotifications.groupBy { it.group }

    val preview = LocalInspectionMode.current
    val mockStatusBar = preview && showMockStatusBar
    val mockHomeIndicator = preview && showMockHomeIndicator
    val safeSides = if (mockStatusBar) {
        WindowInsetsSides.Horizontal
    } else {
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    }

    fun markAsRead(id: String) {
        notifications = notifications.map { notice ->
            if (notice.id == id) notice.copy(isUnread = false) else notice
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = NotificationColors.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(safeSides))
        ) {
            if (mockStatusBar) NotificationStatusBar()

            NotificationHeader(
                unreadCount = unreadCount,
                onMarkAllRead = {
                    notifications = notifications.map { it.copy(isUnread = false) }
                    onMarkAllRead()
                }
            )

            NotificationFilterBar(
                selectedFilter = selectedFilter,
                notifications = notifications,
                onFilterSelected = { selectedFilter = it }
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (visibleNotifications.isEmpty()) {
                    item { EmptyNotificationState() }
                }

                EmployeeNotificationGroup.values().forEach { group ->
                    val groupNotifications = groupedNotifications[group].orEmpty()

                    if (groupNotifications.isNotEmpty()) {
                        item {
                            NotificationSectionHeader(
                                title = if (group == EmployeeNotificationGroup.TODAY) {
                                    "Hari ini"
                                } else {
                                    "Kemarin"
                                },
                                newCount = groupNotifications.count { it.isUnread }
                            )
                        }

                        items(groupNotifications, key = { it.id }) { notification ->
                            NotificationCard(
                                notification = notification,
                                onCardClick = {
                                    markAsRead(notification.id)
                                    onNotificationClick(notification)
                                },
                                onActionClick = {
                                    markAsRead(notification.id)
                                    onNotificationAction(notification)
                                }
                            )
                        }
                    }
                }
            }

            EmployeeBottomNavigation(
                selectedDestination = EmployeeBottomDestination.NOTIFIKASI,
                onDestinationClick = onBottomNavigationClick,
                mockHomeIndicator = mockHomeIndicator
            )
        }
    }
}

@Composable
private fun NotificationHeader(unreadCount: Int, onMarkAllRead: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            NotificationText("Notifikasi", 29, fontFamily = FontFamily.Serif)
            NotificationText(
                text = "$unreadCount belum dibaca · Rabu, 4 November",
                size = 13,
                color = NotificationColors.muted
            )
        }

        IconButton(
            onClick = onMarkAllRead,
            modifier = Modifier.semantics { contentDescription = "Tandai semua dibaca" }
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, NotificationColors.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                NotificationIcon(
                    NotificationIconType.DOUBLE_CHECK,
                    NotificationColors.navActive,
                    Modifier.size(19.dp),
                    strokeWidth = 1.8.dp
                )
            }
        }
    }
}

@Composable
private fun NotificationFilterBar(
    selectedFilter: NotificationFilter,
    notifications: List<EmployeeNotification>,
    onFilterSelected: (NotificationFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotificationFilter.values().forEach { filter ->
            val selected = filter == selectedFilter
            val count = notifications.count { filter.matches(it) }
            val accent = when (filter) {
                NotificationFilter.ALL -> NotificationColors.body
                NotificationFilter.UNREAD -> NotificationColors.orangeDark
                NotificationFilter.ORDER -> NotificationColors.teal
                NotificationFilter.RETURN -> NotificationColors.gold
                NotificationFilter.STATUS -> NotificationColors.blue
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(CircleShape)
                    .background(if (selected) NotificationColors.ink else Color.White)
                    .border(
                        1.dp,
                        if (selected) NotificationColors.ink else NotificationColors.border,
                        CircleShape
                    )
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onFilterSelected(filter) }
                    )
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NotificationText(
                    filter.label, 13,
                    color = if (selected) Color.White else NotificationColors.body,
                    bold = true
                )
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                        .background(if (selected) NotificationColors.body else accent, CircleShape)
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    NotificationText(count.toString(), 10, color = Color.White, bold = true)
                }
            }
        }
    }
}

@Composable
private fun NotificationSectionHeader(title: String, newCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotificationText(title, 15, Modifier.weight(1f), bold = true)
        NotificationText(
            text = if (newCount > 0) "$newCount baru" else "sudah dibaca",
            size = 12,
            color = if (newCount > 0) NotificationColors.orangeDark else NotificationColors.muted,
            bold = newCount > 0
        )
    }
}

private data class NotificationAppearance(
    val icon: NotificationIconType,
    val accent: Color,
    val iconBackground: Color
)

@Composable
private fun NotificationCard(
    notification: EmployeeNotification,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val appearance = when (notification.type) {
        EmployeeNotificationType.NEW_ORDER -> NotificationAppearance(
            NotificationIconType.CLIPBOARD, NotificationColors.teal, NotificationColors.tealBg
        )
        EmployeeNotificationType.ORDER_EDITED -> NotificationAppearance(
            NotificationIconType.REFRESH, NotificationColors.orangeDark, NotificationColors.redBg
        )
        EmployeeNotificationType.RETURN_REMINDER -> NotificationAppearance(
            NotificationIconType.CLOCK, NotificationColors.gold, NotificationColors.goldBg
        )
        EmployeeNotificationType.ORDER_CONFIRMED -> NotificationAppearance(
            NotificationIconType.CHECK_CIRCLE, NotificationColors.blue, NotificationColors.blueBg
        )
    }

    Surface(
        onClick = onCardClick,
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(20.dp),
        border = if (notification.isUnread) {
            BorderStroke(1.5.dp, NotificationColors.unreadBorder)
        } else {
            BorderStroke(1.dp, NotificationColors.border)
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(appearance.iconBackground, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                NotificationIcon(appearance.icon, appearance.accent, Modifier.size(22.dp))
            }

            Column(Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    NotificationText(notification.title, 14, Modifier.weight(1f), bold = true)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (notification.isUnread) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .background(NotificationColors.orange, CircleShape)
                                    .semantics { contentDescription = "Belum dibaca" }
                            )
                        }
                        NotificationText(notification.time, 12, color = NotificationColors.muted)
                    }
                }

                Spacer(Modifier.height(3.dp))
                NotificationText(notification.description, 13, color = NotificationColors.body)
                Spacer(Modifier.height(7.dp))
                HorizontalDivider(color = NotificationColors.divider)

                NotificationText(
                    text = "${notification.actionLabel} ›",
                    size = 13,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(role = Role.Button, onClick = onActionClick)
                        .padding(top = 6.dp, bottom = 2.dp),
                    color = appearance.accent,
                    bold = true
                )
            }
        }
    }
}

@Composable
private fun EmptyNotificationState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(56.dp).background(NotificationColors.tealBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_notifikasi),
                contentDescription = null,
                tint = NotificationColors.teal,
                modifier = Modifier.size(27.dp)
            )
        }

        NotificationText("Tidak ada notifikasi", 16, bold = true, textAlign = TextAlign.Center)
        NotificationText(
            "Belum ada pemberitahuan untuk kategori ini.",
            12, color = NotificationColors.muted, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmployeeBottomNavigation(
    selectedDestination: EmployeeBottomDestination,
    onDestinationClick: (EmployeeBottomDestination) -> Unit,
    mockHomeIndicator: Boolean
) {
    val tabs = listOf(
        Triple(EmployeeBottomDestination.TUGAS, "Tugas", rememberVectorPainter(Icons.Outlined.CheckBox)),
        Triple(EmployeeBottomDestination.PESANAN, "Pesanan", painterResource(R.drawable.ic_pesanan)),
        Triple(EmployeeBottomDestination.SCAN, "Scan", rememberVectorPainter(Icons.Outlined.QrCodeScanner)),
        Triple(EmployeeBottomDestination.NOTIFIKASI, "Notifikasi", painterResource(R.drawable.ic_notifikasi)),
        Triple(EmployeeBottomDestination.LAINNYA, "Lainnya", painterResource(R.drawable.ic_menu))
    )

    val bottomInsets = if (mockHomeIndicator) {
        Modifier
    } else {
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    }

    Surface(color = NotificationColors.navSurface) {
        Column(Modifier.fillMaxWidth().then(bottomInsets)) {
            HorizontalDivider(color = NotificationColors.navBorder)

            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (destination, label, icon) ->
                    val selected = destination == selectedDestination
                    val tint = if (selected) NotificationColors.navActive else NotificationColors.muted

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onDestinationClick(destination) }
                            )
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 64.dp)
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(
                                    if (selected) {
                                        NotificationColors.navActiveBackground
                                    } else {
                                        Color.Transparent
                                    },
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(icon, null, Modifier.size(22.dp), tint = tint)
                            NotificationText(
                                label, 10, color = tint, bold = selected, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (mockHomeIndicator) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(25.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .width(50.dp)
                            .height(4.dp)
                            .background(NotificationColors.ink, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = NotificationColors.ink,
    bold: Boolean = false,
    fontFamily: FontFamily = FontFamily.Default,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = fontFamily,
            fontSize = size.sp,
            lineHeight = (size + 4).sp,
            letterSpacing = 0.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        ),
        textAlign = textAlign
    )
}

private enum class NotificationIconType { DOUBLE_CHECK, CLIPBOARD, REFRESH, CLOCK, CHECK_CIRCLE }

@Composable
private fun NotificationIcon(
    type: NotificationIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.7.dp
) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        val stroke = strokeWidth.toPx()
        val outline = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun point(x: Float, y: Float) = Offset(width * x, height * y)

        when (type) {
            NotificationIconType.DOUBLE_CHECK -> {
                val checks = Path().apply {
                    moveTo(width * 0.08f, height * 0.54f)
                    lineTo(width * 0.29f, height * 0.76f)
                    lineTo(width * 0.64f, height * 0.35f)
                    moveTo(width * 0.39f, height * 0.59f)
                    lineTo(width * 0.53f, height * 0.73f)
                    lineTo(width * 0.91f, height * 0.28f)
                }
                drawPath(checks, tint, style = outline)
            }

            NotificationIconType.CLIPBOARD -> {
                drawRoundRect(
                    color = tint,
                    topLeft = point(0.20f, 0.20f),
                    size = Size(width * 0.60f, height * 0.72f),
                    cornerRadius = CornerRadius(width * 0.08f),
                    style = outline
                )
                drawRoundRect(
                    color = tint,
                    topLeft = point(0.37f, 0.10f),
                    size = Size(width * 0.26f, height * 0.19f),
                    cornerRadius = CornerRadius(width * 0.05f),
                    style = outline
                )
                for (index in 0..2) {
                    val y = 0.45f + index * 0.16f
                    drawLine(tint, point(0.36f, y), point(0.65f, y), stroke, StrokeCap.Round)
                }
            }

            NotificationIconType.REFRESH -> {
                for (angle in listOf(42f, 222f)) {
                    drawArc(
                        color = tint,
                        startAngle = angle,
                        sweepAngle = 155f,
                        useCenter = false,
                        topLeft = point(0.13f, 0.13f),
                        size = Size(width * 0.74f, height * 0.74f),
                        style = outline
                    )
                }
                val arrows = Path().apply {
                    moveTo(width * 0.70f, height * 0.10f)
                    lineTo(width * 0.89f, height * 0.12f)
                    lineTo(width * 0.87f, height * 0.31f)
                    moveTo(width * 0.30f, height * 0.90f)
                    lineTo(width * 0.11f, height * 0.88f)
                    lineTo(width * 0.13f, height * 0.69f)
                }
                drawPath(arrows, tint, style = outline)
            }

            NotificationIconType.CLOCK -> {
                drawCircle(tint, width * 0.39f, point(0.5f, 0.5f), style = outline)
                drawLine(tint, point(0.5f, 0.5f), point(0.5f, 0.27f), stroke, StrokeCap.Round)
                drawLine(tint, point(0.5f, 0.5f), point(0.69f, 0.59f), stroke, StrokeCap.Round)
            }

            NotificationIconType.CHECK_CIRCLE -> {
                drawCircle(tint, width * 0.39f, point(0.5f, 0.5f), style = outline)
                val check = Path().apply {
                    moveTo(width * 0.29f, height * 0.51f)
                    lineTo(width * 0.44f, height * 0.66f)
                    lineTo(width * 0.72f, height * 0.35f)
                }
                drawPath(check, tint, style = outline)
            }
        }
    }
}

@Composable
private fun NotificationStatusBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 45.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotificationText("09.41", 14, Modifier.weight(1f), bold = true)

        Canvas(Modifier.size(width = 19.dp, height = 14.dp)) {
            listOf(0.35f, 0.55f, 0.75f, 1f).forEachIndexed { index, heightFraction ->
                drawRoundRect(
                    color = NotificationColors.ink,
                    topLeft = Offset(
                        index * size.width * 0.24f,
                        size.height * (1f - heightFraction)
                    ),
                    size = Size(size.width * 0.16f, size.height * heightFraction),
                    cornerRadius = CornerRadius(2f)
                )
            }
        }

        NotificationText("86%", 12, bold = true)

        Canvas(Modifier.size(width = 23.dp, height = 13.dp)) {
            drawRoundRect(
                color = NotificationColors.ink,
                topLeft = Offset(0f, 1f),
                size = Size(size.width * 0.88f, size.height - 2f),
                cornerRadius = CornerRadius(3f),
                style = Stroke(1.5.dp.toPx())
            )
            drawRoundRect(
                color = NotificationColors.ink,
                topLeft = Offset(2.dp.toPx(), 3.dp.toPx()),
                size = Size(size.width * 0.69f, size.height - 6.dp.toPx()),
                cornerRadius = CornerRadius(1f)
            )
            drawRoundRect(
                color = NotificationColors.ink,
                topLeft = Offset(size.width * 0.91f, size.height * 0.32f),
                size = Size(size.width * 0.08f, size.height * 0.36f),
                cornerRadius = CornerRadius(1f)
            )
        }
    }
}

@Preview(name = "Notifikasi Employee", showBackground = true, widthDp = 393, heightDp = 1076)
@Composable
private fun NotificationsEmployeeScreenPreview() {
    MaterialTheme(typography = Typography) {
        NotificationsEmployeeScreen(showMockStatusBar = true, showMockHomeIndicator = true)
    }
}