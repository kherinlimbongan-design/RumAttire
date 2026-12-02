package com.example.rumattire

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rumattire.ui.theme.Typography

private object OrdersColors {
    val background = Color(0xFFF7F2E9)
    val paper = Color(0xFFFBF8F2)
    val ink = Color(0xFF3B2A22)
    val brown = Color(0xFF4A3328)
    val muted = Color(0xFF77665A)
    val border = Color(0xFFE6DACA)
    val track = Color(0xFFEADFCF)
    val blue = Color(0xFF2F6FDE)
    val teal = Color(0xFF1E9E8F)
    val orange = Color(0xFFE8704A)
    val bluePale = Color(0xFFE4ECFB)
    val tealPale = Color(0xFFDFF3EF)
    val orangePale = Color(0xFFFDE8DE)
}

enum class OrderFilter(val label: String) {
    ALL("Semua"),
    NEW("Baru"),
    CHECKED("Diperiksa"),
    RECHECK("Cek ulang")
}

data class EmployeeOrderItem(
    val id: String,
    val customer: String,
    val orderCode: String,
    val category: String,
    val pickupDate: String,
    val status: OrderFilter,
    val itemCount: Int,
    val checkedCount: Int,
    val progress: Float,
    val warning: String? = null
)

private val employeeSampleOrders = listOf(
    EmployeeOrderItem(
        id = "1",
        customer = "Nadia & Rizky",
        orderCode = "#WA-26041",
        category = "Sewa",
        pickupDate = "Ambil 4 Nov",
        status = OrderFilter.CHECKED,
        itemCount = 4,
        checkedCount = 2,
        progress = 0.50f
    ),
    EmployeeOrderItem(
        id = "2",
        customer = "Dinda Pratama",
        orderCode = "#WA-26044",
        category = "Sewa",
        pickupDate = "Ambil 6 Nov",
        status = OrderFilter.RECHECK,
        itemCount = 3,
        checkedCount = 2,
        progress = 0.667f,
        warning = "Owner mengubah 1 barang, cek ulang"
    ),
    EmployeeOrderItem(
        id = "3",
        customer = "Salsa Amelia",
        orderCode = "#WA-26047",
        category = "Aksesori",
        pickupDate = "Ambil 8 Nov",
        status = OrderFilter.NEW,
        itemCount = 3,
        checkedCount = 0,
        progress = 0f
    )
)

@Composable
fun EmployeeOrdersScreen(
    modifier: Modifier = Modifier,
    orders: List<EmployeeOrderItem> = employeeSampleOrders,
    onNotificationClick: () -> Unit = {},
    onOrderClick: (EmployeeOrderItem) -> Unit = {},
    onTabClick: (String) -> Unit = {}
) {
    var selectedFilter by rememberSaveable { mutableStateOf(OrderFilter.ALL) }

    val filteredOrders = if (selectedFilter == OrderFilter.ALL) {
        orders
    } else {
        orders.filter { it.status == selectedFilter }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrdersColors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OrdersHeader(orders.size, onNotificationClick)
            }

            item {
                OrderFilterBar(orders, selectedFilter) { selectedFilter = it }
            }

            if (filteredOrders.isEmpty()) {
                item {
                    OrdersEmptyState()
                }
            } else {
                items(filteredOrders) { order ->
                    OrderCard(order) { onOrderClick(order) }
                }

                item {
                    OrdersText(
                        text = "Ketuk pesanan untuk membuka checklist persiapan",
                        size = 12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        color = OrdersColors.muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        OrdersBottomNavigation(onTabClick)
    }
}

@Composable
private fun OrdersHeader(orderCount: Int, onNotificationClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            OrdersText("Pesanan", 22, bold = true)
            OrdersText(
                text = "Dari owner · $orderCount pesanan perlu ditangani",
                size = 12,
                color = OrdersColors.muted
            )
        }

        IconButton(onClick = onNotificationClick) {
            Box {
                Icon(
                    painter = painterResource(R.drawable.ic_notifikasi),
                    contentDescription = "Notifikasi",
                    modifier = Modifier.size(24.dp),
                    tint = OrdersColors.ink
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .background(OrdersColors.orange, CircleShape)
                        .border(1.dp, OrdersColors.background, CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderFilterBar(
    orders: List<EmployeeOrderItem>,
    selectedFilter: OrderFilter,
    onFilterSelected: (OrderFilter) -> Unit
) {
    val countsByStatus = orders.groupingBy { it.status }.eachCount()

    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OrderFilter.values().forEach { filter ->
            val count = if (filter == OrderFilter.ALL) {
                orders.size
            } else {
                countsByStatus[filter] ?: 0
            }

            val countColor = when (filter) {
                OrderFilter.ALL -> OrdersColors.brown
                OrderFilter.NEW -> Color(0xFF08786C)
                OrderFilter.CHECKED -> Color(0xFF235CC1)
                OrderFilter.RECHECK -> Color(0xFFB84E2E)
            }

            OrderFilterChip(filter.label, count, countColor, selectedFilter == filter) {
                onFilterSelected(filter)
            }
        }
    }
}

@Composable
private fun OrderFilterChip(
    label: String,
    count: Int,
    countColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val background = if (selected) OrdersColors.brown else Color.White
    val textColor = if (selected) Color.White else OrdersColors.ink
    val borderColor = if (selected) OrdersColors.brown else OrdersColors.border

    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, borderColor, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OrdersText(label, 11, color = textColor, bold = true)

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                .background(if (selected) Color.White else countColor, CircleShape)
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            OrdersText(
                text = count.toString(),
                size = 9,
                color = if (selected) OrdersColors.brown else Color.White,
                bold = true
            )
        }
    }
}

private data class OrderStatusStyle(
    val label: String,
    val icon: ImageVector,
    val foreground: Color,
    val background: Color
)

private fun orderStatusStyle(status: OrderFilter): OrderStatusStyle =
    when (status) {
        OrderFilter.NEW -> OrderStatusStyle(
            "Baru", Icons.Outlined.Add, Color(0xFF08786C), OrdersColors.tealPale
        )
        OrderFilter.RECHECK -> OrderStatusStyle(
            "Perlu dicek ulang", Icons.Outlined.Refresh, Color(0xFFA44126), OrdersColors.orangePale
        )
        OrderFilter.CHECKED, OrderFilter.ALL -> OrderStatusStyle(
            if (status == OrderFilter.CHECKED) "Sedang diperiksa" else "Semua",
            Icons.Outlined.AccessTime, Color(0xFF235CC1), OrdersColors.bluePale
        )
    }

@Composable
private fun OrderCard(order: EmployeeOrderItem, onClick: () -> Unit) {
    val checked = order.status == OrderFilter.CHECKED
    val statusStyle = orderStatusStyle(order.status)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = Color.White,
        border = if (checked) {
            BorderStroke(1.5.dp, OrdersColors.brown)
        } else {
            BorderStroke(1.dp, OrdersColors.border)
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            OrderCardHeader(order, statusStyle)

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = OrdersColors.border)
            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                OrdersText(
                    text = if (order.status == OrderFilter.RECHECK) {
                        "${order.itemCount} barang · 1 berubah"
                    } else {
                        "${order.itemCount} barang"
                    },
                    size = 12,
                    modifier = Modifier.weight(1f),
                    color = OrdersColors.muted
                )

                OrdersText(
                    text = if (order.status == OrderFilter.NEW) {
                        "Belum dimulai"
                    } else {
                        "${order.checkedCount}/${order.itemCount}"
                    },
                    size = 12,
                    bold = true,
                    textAlign = TextAlign.End
                )
            }

            Spacer(Modifier.height(6.dp))
            OrderProgressBar(order.progress)

            val warning = order.warning
            if (order.status == OrderFilter.RECHECK && warning != null) {
                Spacer(Modifier.height(12.dp))
                RecheckWarning(warning)
            }
        }
    }
}

@Composable
private fun OrderCardHeader(order: EmployeeOrderItem, statusStyle: OrderStatusStyle) {
    val details = listOf(order.orderCode, order.category, order.pickupDate)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showStatusOnRight = maxWidth / LocalDensity.current.fontScale >= 305.dp

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(statusStyle.background, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_pesanan),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = statusStyle.foreground
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showStatusOnRight) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrdersText(order.customer, 15, Modifier.weight(1f), bold = true)
                        OrderStatusBadge(statusStyle, Modifier.widthIn(max = 142.dp))
                    }
                } else {
                    OrdersText(order.customer, 15, bold = true)
                }

                OrdersText(details, 12, color = OrdersColors.muted)

                if (!showStatusOnRight) {
                    Spacer(Modifier.height(4.dp))
                    OrderStatusBadge(statusStyle)
                }
            }
        }
    }
}

@Composable
private fun OrderStatusBadge(style: OrderStatusStyle, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = 24.dp)
            .background(style.background, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(style.icon, null, Modifier.size(13.dp), tint = style.foreground)
        OrdersText(style.label, 11, color = style.foreground, bold = true)
    }
}

@Composable
private fun OrderProgressBar(progress: Float) {
    val value = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(OrdersColors.track)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
            }
    ) {
        if (value > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(listOf(OrdersColors.blue, OrdersColors.teal))
                    )
            )
        }
    }
}

@Composable
private fun RecheckWarning(message: String) {
    val color = Color(0xFFA44126)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(OrdersColors.orangePale, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Outlined.Info, null, Modifier.size(17.dp), tint = color)
        OrdersText(message, 12, Modifier.weight(1f), color = color)
    }
}

@Composable
private fun OrdersEmptyState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_pesanan),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = OrdersColors.muted
        )
        OrdersText("Tidak ada pesanan", 15, bold = true, textAlign = TextAlign.Center)
    }
}

@Composable
private fun OrdersBottomNavigation(onTabClick: (String) -> Unit) {
    val tabs = listOf(
        "Tugas" to rememberVectorPainter(Icons.Outlined.CheckBox),
        "Pesanan" to painterResource(R.drawable.ic_pesanan),
        "Scan" to rememberVectorPainter(Icons.Outlined.QrCodeScanner),
        "Notifikasi" to painterResource(R.drawable.ic_notifikasi),
        "Lainnya" to painterResource(R.drawable.ic_menu)
    )

    Surface(color = OrdersColors.paper) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        ) {
            HorizontalDivider(color = OrdersColors.border)

            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (label, icon) ->
                    val selected = label == "Pesanan"
                    val tint = if (selected) OrdersColors.brown else OrdersColors.muted

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onTabClick(label) }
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
                                    if (selected) OrdersColors.track else Color.Transparent,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(icon, null, Modifier.size(22.dp), tint = tint)
                            OrdersText(
                                label, 10, color = tint, bold = selected, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrdersText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = OrdersColors.ink,
    bold: Boolean = false,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Default,
            fontSize = size.sp,
            lineHeight = (size + 4).sp,
            letterSpacing = 0.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        ),
        textAlign = textAlign
    )
}

@Preview(name = "Pesanan Employee", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun EmployeeOrdersPreview() {
    MaterialTheme(typography = Typography) {
        EmployeeOrdersScreen()
    }
}