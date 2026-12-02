package com.example.rumattire

import android.graphics.Color as AndroidColor
import android.view.Window
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.rumattire.ui.theme.Typography

private object DashboardColors {
    val canvas = Color(0xFFF7F2E9)
    val paper = Color(0xFFFBF8F2)
    val ink = Color(0xFF3B2A22)
    val brown = Color(0xFF4A3328)
    val muted = Color(0xFF77665A)
    val border = Color(0xFFE6DACA)
    val gold = Color(0xFFC9A96E)
    val teal = Color(0xFF1E9E8F)
    val blue = Color(0xFF2F6FDE)
    val orange = Color(0xFFE8704A)
    val track = Color(0xFFEADFCF)
}

@Composable
fun RumAttireEmployeeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = DashboardColors.brown,
            onPrimary = Color.White,
            secondary = DashboardColors.teal,
            background = DashboardColors.canvas,
            onBackground = DashboardColors.ink,
            surface = Color.White,
            onSurface = DashboardColors.ink
        ),
        typography = Typography,
        content = content
    )
}

data class EmployeeDashboardUiState(
    val employeeName: String = "Sari",
    val dateLabel: String = "EMPLOYEE · RABU, 4 NOVEMBER",
    val preparationCount: Int = 2,
    val returnCount: Int = 1,
    val currentOrderCode: String = "#WA-26041",
    val customerName: String = "Nadia & Rizky",
    val pickupInfo: String = "Ambil 4 Nov, 16.00",
    val orderStatus: String = "Sedang diperiksa",
    val progress: Float = 0.5f,
    val checkedItemsLabel: String = "2 dari 4 barang diperiksa · Sari",
    val nextItemName: String = "Veil Tulle Panjang",
    val nextItemCode: String = "VL-003",
    val nextItemSize: String = "All size",
    val nextItemBox: String = "BX-012",
    val returnTitle: String = "Pengembalian Dinda hari ini",
    val returnSubtitle: String = "#WA-26038 · paling lambat 17.00 WIB",
    val hasUnreadNotification: Boolean = true
)

enum class EmployeeTab { TUGAS, PESANAN, SCAN, NOTIFIKASI, LAINNYA }

fun setRumAttireSystemBars(window: Window) {
    window.statusBarColor = AndroidColor.rgb(247, 242, 233)
    window.navigationBarColor = AndroidColor.rgb(251, 248, 242)
    WindowCompat.setDecorFitsSystemWindows(window, true)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }
}

@Composable
fun EmployeeDashboardScreen(
    modifier: Modifier = Modifier,
    state: EmployeeDashboardUiState = EmployeeDashboardUiState(),
    onNotificationClick: () -> Unit = {},
    onPreparationClick: () -> Unit = {},
    onScanClick: () -> Unit = {},
    onReturnsClick: () -> Unit = {},
    onOrderClick: () -> Unit = {},
    onContinueChecklist: () -> Unit = {},
    onReturnClick: () -> Unit = {},
    onTabSelected: (EmployeeTab) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DashboardColors.canvas)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        ) {
            DashboardHeader(state.hasUnreadNotification, onNotificationClick)
            Spacer(Modifier.height(8.dp))

            GreetingCard(state, onPreparationClick)
            Spacer(Modifier.height(16.dp))

            QuickActions(state, onPreparationClick, onScanClick, onReturnsClick)
            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DashboardText("Sedang dikerjakan", 14, Modifier.weight(1f), bold = true)
                DashboardText(state.currentOrderCode, 12, color = DashboardColors.muted)
            }

            Spacer(Modifier.height(8.dp))
            CurrentOrderCard(state, onOrderClick)
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onContinueChecklist,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DashboardColors.brown,
                    contentColor = Color.White
                )
            ) {
                DashboardText("Lanjutkan checklist", 14, color = Color.White, bold = true)
            }

            Spacer(Modifier.height(16.dp))
            ReturnReminder(state, onReturnClick)
        }

        EmployeeBottomNavigation(EmployeeTab.TUGAS, onTabSelected)
    }
}

@Composable
private fun DashboardHeader(hasUnread: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DashboardText("Rum Attire · Employee", 15, Modifier.weight(1f), bold = true)

        IconButton(onClick = onClick) {
            Box {
                Icon(
                    painter = painterResource(R.drawable.ic_notifikasi),
                    contentDescription = if (hasUnread) {
                        "Notifikasi belum dibaca"
                    } else {
                        "Notifikasi"
                    },
                    tint = DashboardColors.ink,
                    modifier = Modifier.size(24.dp)
                )
                if (hasUnread) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(8.dp)
                            .background(DashboardColors.orange, CircleShape)
                            .border(1.dp, DashboardColors.canvas, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun GreetingCard(state: EmployeeDashboardUiState, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 142.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(listOf(Color(0xFF5C4336), Color(0xFF3A2820)))
            )
            .border(1.dp, DashboardColors.gold.copy(alpha = 0.3f), shape)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width - 18.dp.toPx(), 8.dp.toPx())
            drawCircle(
                color = DashboardColors.gold.copy(alpha = 0.15f),
                radius = 64.dp.toPx(),
                center = center,
                style = Stroke(1.dp.toPx())
            )
            drawCircle(
                color = DashboardColors.gold.copy(alpha = 0.13f),
                radius = 94.dp.toPx(),
                center = center,
                style = Stroke(1.dp.toPx())
            )
        }

        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DashboardText(
                    state.dateLabel, 10, Modifier.weight(1f), DashboardColors.gold, bold = true
                )
                Spacer(Modifier.width(8.dp))
                DashboardText("R / A", 18, color = DashboardColors.gold)
            }

            Spacer(Modifier.height(8.dp))
            DashboardText(
                text = "Selamat bekerja, ${state.employeeName}",
                size = 27,
                color = Color(0xFFFFF8EE),
                fontFamily = FontFamily.Serif
            )

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = DashboardColors.gold.copy(alpha = 0.32f))
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).background(Color(0xFF3CC4B3), CircleShape))
                DashboardText(
                    text = "${state.preparationCount} pesanan perlu disiapkan hari ini",
                    size = 11,
                    modifier = Modifier.weight(1f, fill = false),
                    color = Color(0xFFEFE2D2)
                )
                Icon(
                    Icons.Outlined.ChevronRight, null,
                    Modifier.size(14.dp), tint = DashboardColors.gold
                )
            }
        }
    }
}

private data class DashboardAction(
    val label: String,
    val icon: Painter,
    val tint: Color,
    val background: Color,
    val count: Int?,
    val onClick: () -> Unit
)

@Composable
private fun QuickActions(
    state: EmployeeDashboardUiState,
    onPreparationClick: () -> Unit,
    onScanClick: () -> Unit,
    onReturnsClick: () -> Unit
) {
    val actions = listOf(
        DashboardAction(
            "Persiapan", rememberVectorPainter(Icons.Outlined.CheckBox),
            DashboardColors.teal, Color(0xFFDFF3EF), state.preparationCount, onPreparationClick
        ),
        DashboardAction(
            "Scan QR", rememberVectorPainter(Icons.Outlined.QrCodeScanner),
            Color(0xFF7B61D9), Color(0xFFECE7FB), null, onScanClick
        ),
        DashboardAction(
            "Kembali", painterResource(R.drawable.ic_box),
            DashboardColors.orange, Color(0xFFFDE8DE), state.returnCount, onReturnsClick
        )
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth / LocalDensity.current.fontScale >= 278.dp) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                actions.forEach { action ->
                    QuickActionCard(action, Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.forEach { action ->
                    QuickActionCard(action, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(action: DashboardAction, modifier: Modifier) {
    Surface(
        onClick = action.onClick,
        modifier = modifier.heightIn(min = 78.dp),
        shape = RoundedCornerShape(15.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DashboardColors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                IconTile(action.icon, action.background, action.tint, 34, 20)

                val count = action.count
                if (count != null && count > 0) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                            .background(action.tint, CircleShape)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DashboardText(count.toString(), 10, color = Color.White, bold = true)
                    }
                }
            }
            DashboardText(action.label, 13, bold = true)
        }
    }
}

@Composable
private fun CurrentOrderCard(state: EmployeeDashboardUiState, onClick: () -> Unit) {
    val progress = state.progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    val percent = (progress * 100).toInt()

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, DashboardColors.brown)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sideBySide = maxWidth / LocalDensity.current.fontScale >= 305.dp

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(
                        painterResource(R.drawable.ic_pesanan),
                        Color(0xFFF3EBDD), DashboardColors.brown, 40, 24
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (sideBySide) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DashboardText(
                                    state.customerName, 15, Modifier.weight(1f), bold = true
                                )
                                OrderStatus(state.orderStatus, Modifier.widthIn(max = 142.dp))
                            }
                        } else {
                            DashboardText(state.customerName, 15, bold = true)
                        }

                        DashboardText(
                            text = "${state.currentOrderCode} · ${state.pickupInfo}",
                            size = 11,
                            color = DashboardColors.muted
                        )

                        if (!sideBySide) {
                            Spacer(Modifier.height(2.dp))
                            OrderStatus(state.orderStatus)
                        }
                    }
                }
            }

            Spacer(Modifier.height(13.dp))
            HorizontalDivider(color = DashboardColors.border)
            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DashboardText("Kemajuan pesanan", 12, Modifier.weight(1f), DashboardColors.muted)
                DashboardText("$percent%", 13, bold = true)
            }

            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(DashboardColors.track)
                    .semantics {
                        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                    }
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(DashboardColors.blue, DashboardColors.teal)
                            )
                        )
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Outlined.AccessTime, null,
                    Modifier.size(16.dp), tint = DashboardColors.muted
                )
                DashboardText(
                    state.checkedItemsLabel, 12, Modifier.weight(1f), DashboardColors.muted
                )
            }

            Spacer(Modifier.height(10.dp))
            NextItemPreview(state)
        }
    }
}

@Composable
private fun OrderStatus(status: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFE4ECFB))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.AccessTime, null, Modifier.size(15.dp), tint = DashboardColors.blue)
        DashboardText(status, 11, color = Color(0xFF235CC1), bold = true)
    }
}

@Composable
private fun NextItemPreview(state: EmployeeDashboardUiState) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .background(DashboardColors.canvas, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        val sideBySide = maxWidth / LocalDensity.current.fontScale >= 280.dp

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile(
                painterResource(R.drawable.ic_detail_garment),
                Color.White, DashboardColors.brown, 28, 20
            )
            Column(Modifier.weight(1f)) {
                DashboardText(state.nextItemName, 13, bold = true)
                DashboardText(
                    text = "Berikutnya · ${state.nextItemCode} · ${state.nextItemSize}",
                    size = 11,
                    color = DashboardColors.muted
                )

                if (!sideBySide) {
                    Spacer(Modifier.height(4.dp))
                    BoxCode(state.nextItemBox)
                }
            }

            if (sideBySide) {
                BoxCode(state.nextItemBox, Modifier.widthIn(max = 104.dp))
            }
        }
    }
}

@Composable
private fun BoxCode(code: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Color.White, CircleShape)
            .border(1.dp, DashboardColors.border, CircleShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(R.drawable.ic_box), null,
            Modifier.size(14.dp), tint = DashboardColors.brown
        )
        DashboardText(code, 11, color = DashboardColors.brown, bold = true)
    }
}

@Composable
private fun ReturnReminder(state: EmployeeDashboardUiState, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        color = Color(0xFFFDF4DE),
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, Color(0xFFEBCB82))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val accent = Color(0xFF9A6A00)
            Box(
                Modifier.size(32.dp).background(Color(0xFFFBE5AE), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.AccessTime, null, Modifier.size(18.dp), tint = accent)
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                DashboardText(state.returnTitle, 13, color = Color(0xFF5A3E00), bold = true)
                DashboardText(state.returnSubtitle, 11, color = Color(0xFF795516))
            }

            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = accent)
        }
    }
}

@Composable
private fun EmployeeBottomNavigation(
    selectedTab: EmployeeTab,
    onTabSelected: (EmployeeTab) -> Unit
) {
    val tabs = listOf(
        Triple(EmployeeTab.TUGAS, "Tugas", rememberVectorPainter(Icons.Outlined.CheckBox)),
        Triple(EmployeeTab.PESANAN, "Pesanan", painterResource(R.drawable.ic_pesanan)),
        Triple(EmployeeTab.SCAN, "Scan", rememberVectorPainter(Icons.Outlined.QrCodeScanner)),
        Triple(EmployeeTab.NOTIFIKASI, "Notifikasi", painterResource(R.drawable.ic_notifikasi)),
        Triple(EmployeeTab.LAINNYA, "Lainnya", painterResource(R.drawable.ic_menu))
    )

    Surface(color = DashboardColors.paper) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        ) {
            HorizontalDivider(color = DashboardColors.border)

            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (tab, label, icon) ->
                    val selected = tab == selectedTab
                    val tint = if (selected) DashboardColors.brown else DashboardColors.muted

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onTabSelected(tab) }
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
                                    if (selected) DashboardColors.track else Color.Transparent,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(icon, null, Modifier.size(22.dp), tint = tint)
                            DashboardText(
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
private fun IconTile(
    icon: Painter,
    background: Color,
    tint: Color,
    tileSize: Int,
    iconSize: Int
) {
    Box(
        modifier = Modifier
            .size(tileSize.dp)
            .background(background, RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(iconSize.dp), tint = tint)
    }
}

@Composable
private fun DashboardText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = DashboardColors.ink,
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

@Preview(name = "Beranda Employee", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun EmployeeDashboardPreview() {
    RumAttireEmployeeTheme {
        EmployeeDashboardScreen()
    }
}