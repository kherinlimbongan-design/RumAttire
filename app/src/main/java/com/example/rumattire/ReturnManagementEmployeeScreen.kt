package com.example.rumattire

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================
// COLOR PALETTE
// ============================================================

private val ReturnBackground = Color(0xFFF7F2E9)
private val ReturnCard = Color(0xFFFFFFFF)
private val ReturnFooterBg = Color(0xFFFBF8F2)
private val ReturnBrown = Color(0xFF3B2A22)
private val ReturnSecondary = Color(0xFF998779)
private val ReturnMuted = Color(0xFF5A4A3F)
private val ReturnBorder = Color(0xFFE6DACA)

private val ReturnHeroStart = Color(0xFF5C4336)
private val ReturnHeroEnd = Color(0xFF3A2820)
private val ReturnGold = Color(0xFFD5B66C)
private val ReturnProgressTrack = Color(0xFF6B5A50)

private val ReturnSuccessBg = Color(0xFFDFF3EF)
private val ReturnSuccess = Color(0xFF1E9E8F)
private val ReturnSuccessDark = Color(0xFF17756A)
private val ReturnSuccessBorder = Color(0xFFBFE3DB)

private val ReturnDangerBg = Color(0xFFFCE5DB)
private val ReturnDanger = Color(0xFFE8714A)
private val ReturnDangerDark = Color(0xFFC4502A)
private val ReturnDangerBorder = Color(0xFFF4B9A2)

private val ReturnWarningBg = Color(0xFFFBF1D3)
private val ReturnWarning = Color(0xFFE3A93B)
private val ReturnWarningDark = Color(0xFF8A6410)

private val ReturnPurple = Color(0xFF6C5CE7)
private val ReturnPurpleBg = Color(0xFFEEEAFE)

private val ReturnItemIconBg = Color(0xFFF3EBDD)
private val ReturnNoteBg = Color(0xFFFDF0EA)
private val ReturnDisabled = Color(0xFFD9CDBD)


// ============================================================
// DATA MODEL
// ============================================================

internal enum class ReturnCondition {
    GOOD,
    DAMAGED,
    MISSING,
    PENDING
}

internal enum class ReturnItemIcon {
    SHIRT,
    CROWN
}

internal data class ReturnItemUi(
    val id: String,
    val name: String,
    val sku: String,
    val variant: String,
    val boxId: String,
    val icon: ReturnItemIcon,
    val condition: ReturnCondition,
    val note: String? = null,
    val highlighted: Boolean = false
)

data class ReturnItemResult(
    val itemId: String,
    val condition: String,
    val note: String?
)

internal fun initialReturnItems() = listOf(

    ReturnItemUi(
        id = "GN-021",
        name = "Gaun Satin Champagne",
        sku = "GN-021",
        variant = "Ukuran M",
        boxId = "BX-004",
        icon = ReturnItemIcon.SHIRT,
        condition = ReturnCondition.GOOD,
        highlighted = true
    ),

    ReturnItemUi(
        id = "SL-005",
        name = "Selendang Songket Emas",
        sku = "SL-005",
        variant = "All size",
        boxId = "BX-009",
        icon = ReturnItemIcon.SHIRT,
        condition = ReturnCondition.GOOD
    ),

    ReturnItemUi(
        id = "AC-011",
        name = "Tiara Mutiara",
        sku = "AC-011",
        variant = "All size",
        boxId = "BX-012",
        icon = ReturnItemIcon.CROWN,
        condition = ReturnCondition.DAMAGED,
        note = "Mutiara lepas 2 butir."
    ),

    ReturnItemUi(
        id = "CV-016",
        name = "Cover Garment",
        sku = "CV-016",
        variant = "All size",
        boxId = "BX-004",
        icon = ReturnItemIcon.SHIRT,
        condition = ReturnCondition.PENDING
    )
)


// ============================================================
// MAIN SCREEN
// ============================================================

@Composable
internal fun ReturnManagementEmployeeScreen(
    modifier: Modifier = Modifier,
    orderId: String = "#WA-26038",
    customerName: String = "Dinda & Arif",
    returnSubtitle: String = "Sewa · paling lambat kembali 17.00 WIB",
    employeeName: String = "Sari",
    initialItems: List<ReturnItemUi> = initialReturnItems(),
    onBack: () -> Unit = {},
    onItemStatusChanged: (String, String) -> Unit = { _, _ -> },
    onAddDamagePhoto: (String) -> Unit = {},
    onFinishReturn: (List<ReturnItemResult>) -> Unit = {}
) {

    BackHandler(onBack = onBack)

    var items by remember(initialItems) {
        mutableStateOf(initialItems)
    }

    val totalItems = items.size

    val goodCount = items.count {
        it.condition == ReturnCondition.GOOD
    }

    val damagedCount = items.count {
        it.condition == ReturnCondition.DAMAGED ||
                it.condition == ReturnCondition.MISSING
    }

    val pendingCount = items.count {
        it.condition == ReturnCondition.PENDING
    }

    val inspectedCount = totalItems - pendingCount
    val remainingCount = pendingCount

    val progress = if (totalItems > 0) {
        inspectedCount.toFloat() / totalItems.toFloat()
    } else {
        0f
    }

    val updateCondition: (String, ReturnCondition) -> Unit =
        { itemId, newCondition ->

            items = items.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        condition = newCondition,
                        note = if (newCondition == ReturnCondition.DAMAGED) {
                            item.note ?: "Terdapat kerusakan saat dikembalikan."
                        } else {
                            item.note
                        }
                    )
                } else {
                    item
                }
            }

            onItemStatusChanged(itemId, newCondition.name)
        }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ReturnBackground)
    ) {

        // FIXED HEADER
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp)
        ) {
            ReturnHeader(
                orderId = orderId,
                onBack = onBack
            )
        }

        // SCROLLABLE CONTENT
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // ORDER INFORMATION
            item(key = "hero") {
                ReturnHeroCard(
                    customerName = customerName,
                    returnSubtitle = returnSubtitle,
                    employeeName = employeeName,
                    inspectedCount = inspectedCount,
                    totalItems = totalItems,
                    progress = progress
                )
            }

            // SUMMARY CARDS
            item(key = "summary") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    ReturnSummaryCard(
                        modifier = Modifier.weight(1f),
                        count = goodCount,
                        label = "Baik",
                        icon = ReturnGlyphType.CHECK,
                        iconBackground = ReturnSuccessBg,
                        iconColor = ReturnSuccess,
                        countColor = ReturnSuccess
                    )

                    ReturnSummaryCard(
                        modifier = Modifier.weight(1f),
                        count = damagedCount,
                        label = "Rusak",
                        icon = ReturnGlyphType.WARNING,
                        iconBackground = ReturnDangerBg,
                        iconColor = ReturnDanger,
                        countColor = ReturnDanger
                    )

                    ReturnSummaryCard(
                        modifier = Modifier.weight(1f),
                        count = pendingCount,
                        label = "Belum",
                        icon = ReturnGlyphType.CLOCK,
                        iconBackground = ReturnWarningBg,
                        iconColor = ReturnWarning,
                        countColor = ReturnWarning
                    )
                }
            }

            // SECTION TITLE
            item(key = "section-title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp)
                        .heightIn(min = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Text(
                        text = "Pemeriksaan barang",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ReturnBrown
                    )

                    Text(
                        text = "$totalItems barang",
                        fontSize = 12.sp,
                        color = ReturnSecondary
                    )
                }
            }

            // RETURN ITEM LIST
            items(
                items = items,
                key = { it.id }
            ) { item ->

                ReturnItemCard(
                    item = item,
                    onConditionSelected = { condition ->
                        updateCondition(item.id, condition)
                    },
                    onAddPhoto = {
                        onAddDamagePhoto(item.id)
                    }
                )
            }
        }

        // FIXED BOTTOM ACTION
        ReturnFooter(
            remainingCount = remainingCount,
            enabled = totalItems > 0 && remainingCount == 0,
            onFinish = {
                if (totalItems > 0 && remainingCount == 0) {
                    onFinishReturn(
                        items.map {
                            ReturnItemResult(
                                itemId = it.id,
                                condition = it.condition.name,
                                note = it.note
                            )
                        }
                    )
                }
            }
        )
    }
}


// ============================================================
// HEADER
// ============================================================

@Composable
private fun ReturnHeader(
    orderId: String,
    onBack: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp)
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClick = onBack
                ),
            contentAlignment = Alignment.Center
        ) {

            ReturnGlyph(
                type = ReturnGlyphType.BACK,
                tint = ReturnBrown,
                modifier = Modifier.size(22.dp),
                strokeWidth = 1.8.dp
            )
        }

        Spacer(Modifier.width(4.dp))

        Text(
            text = "Pengembalian barang",
            modifier = Modifier.weight(1f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = ReturnBrown,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = orderId,
            fontSize = 11.sp,
            color = ReturnSecondary,
            maxLines = 1
        )
    }
}


// ============================================================
// HERO ORDER CARD
// ============================================================

@Composable
private fun ReturnHeroCard(
    customerName: String,
    returnSubtitle: String,
    employeeName: String,
    inspectedCount: Int,
    totalItems: Int,
    progress: Float
) {

    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 100.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ReturnHeroStart,
                        ReturnHeroEnd
                    )
                )
            )
            .border(
                width = 1.dp,
                color = Color(0xFF80664E),
                shape = shape
            )
    ) {

        Canvas(
            modifier = Modifier.matchParentSize()
        ) {

            val center = Offset(
                x = size.width - 18.dp.toPx(),
                y = 18.dp.toPx()
            )

            drawCircle(
                color = ReturnGold.copy(alpha = 0.13f),
                radius = 76.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            drawCircle(
                color = ReturnGold.copy(alpha = 0.13f),
                radius = 101.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = 12.dp
                )
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Text(
                    text = "PENGEMBALIAN · HARI INI",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReturnGold,
                    letterSpacing = 0.2.sp
                )

                Text(
                    text = "$inspectedCount/$totalItems diperiksa",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReturnGold
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = customerName,
                fontSize = 22.sp,
                fontFamily = FontFamily.Serif,
                color = Color.White,
                lineHeight = 27.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(1.dp))

            Text(
                text = returnSubtitle,
                fontSize = 11.sp,
                color = Color(0xFFD8C9BC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ReturnProgressTrack)
            ) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF3B82F6),
                                    Color(0xFF3CC4B3)
                                )
                            )
                        )
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Petugas $employeeName · periksa kondisi setiap barang",
                fontSize = 10.sp,
                color = Color(0xFFD8C9BC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


// ============================================================
// SUMMARY CARD
// ============================================================

@Composable
private fun ReturnSummaryCard(
    modifier: Modifier = Modifier,
    count: Int,
    label: String,
    icon: ReturnGlyphType,
    iconBackground: Color,
    iconColor: Color,
    countColor: Color
) {

    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .height(72.dp)
            .clip(shape)
            .background(ReturnCard)
            .border(
                width = 1.dp,
                color = ReturnBorder,
                shape = shape
            )
    ) {

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 9.dp)
                .size(30.dp)
                .background(
                    iconBackground,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {

            ReturnGlyph(
                type = icon,
                tint = iconColor,
                modifier = Modifier.size(16.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 9.dp, end = 9.dp)
                .size(20.dp)
                .background(
                    countColor,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {

            Text(
                text = count.toString(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Text(
            text = label,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = 10.dp,
                    bottom = 8.dp
                ),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = ReturnBrown
        )
    }
}


// ============================================================
// RETURN ITEM CARD
// ============================================================

@Composable
private fun ReturnItemCard(
    item: ReturnItemUi,
    onConditionSelected: (ReturnCondition) -> Unit,
    onAddPhoto: () -> Unit
) {

    val shape = RoundedCornerShape(14.dp)

    val borderColor = when {
        item.condition == ReturnCondition.DAMAGED ->
            ReturnDangerBorder

        item.highlighted &&
                item.condition == ReturnCondition.GOOD ->
            ReturnSuccessBorder

        else -> ReturnBorder
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ReturnCard)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = shape
            )
            .padding(14.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ReturnItemIconBg),
                contentAlignment = Alignment.Center
            ) {

                ReturnGlyph(
                    type = if (
                        item.icon == ReturnItemIcon.CROWN
                    ) {
                        ReturnGlyphType.CROWN
                    } else {
                        ReturnGlyphType.SHIRT
                    },
                    tint = ReturnMuted,
                    modifier = Modifier.size(19.dp),
                    strokeWidth = 1.7.dp
                )
            }

            Spacer(Modifier.width(11.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReturnBrown,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(2.dp))

                Text(
                    text = "${item.sku} · ${item.variant}",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = ReturnSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(6.dp))

            ReturnStatusPill(
                condition = item.condition
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ReturnBorder)
        )

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 21.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = "Kembali ke box",
                fontSize = 10.sp,
                color = ReturnSecondary
            )

            Spacer(Modifier.width(12.dp))

            Row(
                modifier = Modifier
                    .height(21.dp)
                    .clip(CircleShape)
                    .background(ReturnPurpleBg)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                ReturnGlyph(
                    type = ReturnGlyphType.BOX,
                    tint = ReturnPurple,
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.5.dp
                )

                Spacer(Modifier.width(5.dp))

                Text(
                    text = item.boxId.ifBlank { "-" },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReturnPurple
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            ConditionActionButton(
                modifier = Modifier.weight(1f),
                label = "Baik",
                icon = ReturnGlyphType.CHECK,
                selected = item.condition == ReturnCondition.GOOD,
                activeColor = ReturnSuccess,
                iconColor = ReturnSuccess,
                onClick = {
                    onConditionSelected(ReturnCondition.GOOD)
                }
            )

            ConditionActionButton(
                modifier = Modifier.weight(1f),
                label = "Rusak",
                icon = ReturnGlyphType.WARNING,
                selected = item.condition == ReturnCondition.DAMAGED,
                activeColor = ReturnDanger,
                iconColor = ReturnDanger,
                onClick = {
                    onConditionSelected(ReturnCondition.DAMAGED)
                }
            )

            ConditionActionButton(
                modifier = Modifier.weight(1f),
                label = "Hilang",
                icon = ReturnGlyphType.MISSING,
                selected = item.condition == ReturnCondition.MISSING,
                activeColor = ReturnPurple,
                iconColor = ReturnPurple,
                onClick = {
                    onConditionSelected(ReturnCondition.MISSING)
                }
            )
        }

        if (item.condition == ReturnCondition.DAMAGED) {

            Spacer(Modifier.height(10.dp))

            ReturnDamageNote(
                note = item.note
                    ?: "Tambahkan catatan kerusakan.",
                onAddPhoto = onAddPhoto
            )
        }
    }
}


// ============================================================
// STATUS PILL
// ============================================================

@Composable
private fun ReturnStatusPill(
    condition: ReturnCondition
) {

    val backgroundColor: Color
    val textColor: Color
    val label: String
    val icon: ReturnGlyphType

    when (condition) {

        ReturnCondition.GOOD -> {
            backgroundColor = ReturnSuccessBg
            textColor = ReturnSuccessDark
            label = "Baik"
            icon = ReturnGlyphType.CHECK
        }

        ReturnCondition.DAMAGED -> {
            backgroundColor = ReturnDangerBg
            textColor = ReturnDangerDark
            label = "Ada kerusakan"
            icon = ReturnGlyphType.WARNING
        }

        ReturnCondition.MISSING -> {
            backgroundColor = ReturnPurpleBg
            textColor = ReturnPurple
            label = "Hilang"
            icon = ReturnGlyphType.MISSING
        }

        ReturnCondition.PENDING -> {
            backgroundColor = ReturnWarningBg
            textColor = ReturnWarningDark
            label = "Belum diperiksa"
            icon = ReturnGlyphType.CLOCK
        }
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .padding(
                horizontal = 8.dp,
                vertical = 5.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        ReturnGlyph(
            type = icon,
            tint = textColor,
            modifier = Modifier.size(12.dp),
            strokeWidth = 1.7.dp
        )

        Spacer(Modifier.width(4.dp))

        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1
        )
    }
}


// ============================================================
// CONDITION BUTTON
// ============================================================

@Composable
private fun ConditionActionButton(
    modifier: Modifier = Modifier,
    label: String,
    icon: ReturnGlyphType,
    selected: Boolean,
    activeColor: Color,
    iconColor: Color,
    onClick: () -> Unit
) {

    val shape = RoundedCornerShape(12.dp)

    val backgroundColor = if (selected) {
        activeColor
    } else {
        Color.White
    }

    val contentColor = if (selected) {
        Color.White
    } else {
        iconColor
    }

    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(backgroundColor)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) {
                    activeColor
                } else {
                    ReturnBorder
                },
                shape = shape
            )
            .clickable(
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {

            ReturnGlyph(
                type = icon,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
                strokeWidth = 1.8.dp
            )

            Spacer(Modifier.width(5.dp))

            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    Color.White
                } else {
                    ReturnMuted
                },
                maxLines = 1
            )
        }
    }
}


// ============================================================
// DAMAGE NOTE
// ============================================================

@Composable
private fun ReturnDamageNote(
    note: String,
    onAddPhoto: () -> Unit
) {

    val shape = RoundedCornerShape(11.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ReturnNoteBg)
            .border(
                width = 1.dp,
                color = ReturnDangerBorder,
                shape = shape
            )
            .padding(
                horizontal = 11.dp,
                vertical = 7.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = "CATATAN",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                color = ReturnDangerDark
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = note,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = ReturnMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(
                    1.dp,
                    ReturnDangerBorder,
                    CircleShape
                )
                .clickable(
                    role = Role.Button,
                    onClick = onAddPhoto
                ),
            contentAlignment = Alignment.Center
        ) {

            ReturnGlyph(
                type = ReturnGlyphType.CAMERA,
                tint = ReturnDanger,
                modifier = Modifier.size(19.dp),
                strokeWidth = 1.7.dp
            )
        }
    }
}


// ============================================================
// FIXED BOTTOM FOOTER
// ============================================================

@Composable
private fun ReturnFooter(
    remainingCount: Int,
    enabled: Boolean,
    onFinish: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ReturnFooterBg)
            .drawBehind {

                drawLine(
                    color = ReturnBorder,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                horizontal = 16.dp,
                vertical = 12.dp
            )
    ) {

        Text(
            text = if (remainingCount > 0) {
                "Periksa $remainingCount barang lagi untuk menyelesaikan"
            } else {
                "Semua barang sudah diperiksa"
            },
            modifier = Modifier.fillMaxWidth(),
            fontSize = 11.sp,
            lineHeight = 17.sp,
            color = ReturnSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(9.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (enabled) {
                        ReturnBrown
                    } else {
                        ReturnDisabled
                    }
                )
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onFinish
                ),
            contentAlignment = Alignment.Center
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {

                ReturnGlyph(
                    type = ReturnGlyphType.CHECK,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Selesaikan pengembalian",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}


// ============================================================
// CUSTOM VECTOR ICONS
// ============================================================

private enum class ReturnGlyphType {
    BACK,
    CHECK,
    WARNING,
    CLOCK,
    BOX,
    SHIRT,
    CROWN,
    MISSING,
    CAMERA
}

@Composable
private fun ReturnGlyph(
    type: ReturnGlyphType,
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
    strokeWidth: Dp = 1.8.dp
) {

    Canvas(modifier = modifier) {

        val w = size.width
        val h = size.height
        val sw = strokeWidth.toPx()

        fun point(x: Float, y: Float) =
            Offset(w * x, h * y)

        val outline = Stroke(
            width = sw,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        when (type) {

            ReturnGlyphType.BACK -> {

                drawLine(
                    tint,
                    point(0.85f, 0.5f),
                    point(0.15f, 0.5f),
                    sw,
                    StrokeCap.Round
                )

                drawLine(
                    tint,
                    point(0.15f, 0.5f),
                    point(0.48f, 0.17f),
                    sw,
                    StrokeCap.Round
                )

                drawLine(
                    tint,
                    point(0.15f, 0.5f),
                    point(0.48f, 0.83f),
                    sw,
                    StrokeCap.Round
                )
            }

            ReturnGlyphType.CHECK -> {

                val path = Path().apply {
                    moveTo(w * 0.18f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.75f)
                    lineTo(w * 0.84f, h * 0.25f)
                }

                drawPath(
                    path = path,
                    color = tint,
                    style = outline
                )
            }

            ReturnGlyphType.WARNING -> {

                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.93f, h * 0.86f)
                    lineTo(w * 0.07f, h * 0.86f)
                    close()
                }

                drawPath(
                    path = path,
                    color = tint,
                    style = outline
                )

                drawLine(
                    tint,
                    point(0.5f, 0.34f),
                    point(0.5f, 0.58f),
                    sw,
                    StrokeCap.Round
                )

                drawCircle(
                    color = tint,
                    radius = sw * 0.75f,
                    center = point(0.5f, 0.72f)
                )
            }

            ReturnGlyphType.CLOCK -> {

                drawCircle(
                    color = tint,
                    radius = w * 0.39f,
                    center = point(0.5f, 0.5f),
                    style = outline
                )

                drawLine(
                    tint,
                    point(0.5f, 0.5f),
                    point(0.5f, 0.27f),
                    sw,
                    StrokeCap.Round
                )

                drawLine(
                    tint,
                    point(0.5f, 0.5f),
                    point(0.69f, 0.59f),
                    sw,
                    StrokeCap.Round
                )
            }

            ReturnGlyphType.BOX -> {

                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.88f, h * 0.30f)
                    lineTo(w * 0.88f, h * 0.72f)
                    lineTo(w * 0.5f, h * 0.92f)
                    lineTo(w * 0.12f, h * 0.72f)
                    lineTo(w * 0.12f, h * 0.30f)
                    close()
                }

                drawPath(
                    path = path,
                    color = tint,
                    style = outline
                )

                drawLine(
                    tint,
                    point(0.12f, 0.30f),
                    point(0.5f, 0.51f),
                    sw
                )

                drawLine(
                    tint,
                    point(0.88f, 0.30f),
                    point(0.5f, 0.51f),
                    sw
                )

                drawLine(
                    tint,
                    point(0.5f, 0.51f),
                    point(0.5f, 0.92f),
                    sw
                )
            }

            ReturnGlyphType.SHIRT -> {

                val path = Path().apply {

                    moveTo(w * 0.36f, h * 0.15f)
                    lineTo(w * 0.23f, h * 0.21f)

                    lineTo(w * 0.08f, h * 0.43f)
                    lineTo(w * 0.24f, h * 0.58f)

                    lineTo(w * 0.34f, h * 0.47f)
                    lineTo(w * 0.34f, h * 0.90f)

                    lineTo(w * 0.66f, h * 0.90f)
                    lineTo(w * 0.66f, h * 0.47f)

                    lineTo(w * 0.76f, h * 0.58f)
                    lineTo(w * 0.92f, h * 0.43f)

                    lineTo(w * 0.77f, h * 0.21f)
                    lineTo(w * 0.64f, h * 0.15f)

                    quadraticTo(
                        w * 0.5f,
                        h * 0.35f,
                        w * 0.36f,
                        h * 0.15f
                    )

                    close()
                }

                drawPath(
                    path = path,
                    color = tint,
                    style = outline
                )
            }

            ReturnGlyphType.CROWN -> {

                val path = Path().apply {

                    moveTo(w * 0.13f, h * 0.30f)
                    lineTo(w * 0.31f, h * 0.49f)
                    lineTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.69f, h * 0.49f)
                    lineTo(w * 0.87f, h * 0.30f)

                    lineTo(w * 0.81f, h * 0.76f)
                    lineTo(w * 0.19f, h * 0.76f)
                    close()
                }

                drawPath(
                    path = path,
                    color = tint,
                    style = outline
                )

                drawLine(
                    tint,
                    point(0.19f, 0.88f),
                    point(0.81f, 0.88f),
                    sw,
                    StrokeCap.Round
                )
            }

            ReturnGlyphType.MISSING -> {

                drawCircle(
                    color = tint,
                    radius = w * 0.38f,
                    center = point(0.5f, 0.5f),
                    style = outline
                )

                drawLine(
                    tint,
                    point(0.36f, 0.36f),
                    point(0.64f, 0.64f),
                    sw,
                    StrokeCap.Round
                )

                drawLine(
                    tint,
                    point(0.64f, 0.36f),
                    point(0.36f, 0.64f),
                    sw,
                    StrokeCap.Round
                )
            }

            ReturnGlyphType.CAMERA -> {

                drawRoundRect(
                    color = tint,
                    topLeft = point(0.10f, 0.29f),
                    size = Size(w * 0.80f, h * 0.57f),
                    cornerRadius = CornerRadius(
                        w * 0.10f,
                        h * 0.10f
                    ),
                    style = outline
                )

                val top = Path().apply {
                    moveTo(w * 0.31f, h * 0.29f)
                    lineTo(w * 0.39f, h * 0.16f)
                    lineTo(w * 0.62f, h * 0.16f)
                    lineTo(w * 0.70f, h * 0.29f)
                }

                drawPath(
                    path = top,
                    color = tint,
                    style = outline
                )

                drawCircle(
                    color = tint,
                    radius = w * 0.16f,
                    center = point(0.5f, 0.57f),
                    style = outline
                )
            }
        }
    }
}


// ============================================================
// PREVIEW
// ============================================================

@Preview(
    name = "Return Management Employee",
    showBackground = true,
    showSystemUi = true,
    widthDp = 393,
    heightDp = 852
)
@Composable
private fun ReturnManagementEmployeeScreenPreview() {

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF4A3328),
            onPrimary = Color.White,
            background = ReturnBackground,
            onBackground = ReturnBrown,
            surface = ReturnCard,
            onSurface = ReturnBrown
        )
    ) {

        ReturnManagementEmployeeScreen(
            onBack = {},
            onItemStatusChanged = { _, _ -> },
            onAddDamagePhoto = {},
            onFinishReturn = {}
        )
    }
}