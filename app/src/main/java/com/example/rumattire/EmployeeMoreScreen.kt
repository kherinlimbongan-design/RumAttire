package com.example.rumattire

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val EmployeeMoreBackground = Color(0xFFF7F2E9)
private val EmployeeMoreBrown = Color(0xFF3B2A22)
private val EmployeeMoreMuted = Color(0xFF77665A)
private val EmployeeMoreGold = Color(0xFFC9A96E)
private val EmployeeMoreBorder = Color(0xFFE6DACA)
private val EmployeeMorePaper = Color(0xFFFBF8F2)
private val EmployeeMoreTrack = Color(0xFFEADFCF)
private val EmployeeMoreRed = Color(0xFFD64B5E)

@Composable
fun EmployeeMoreScreen(
    name: String,
    email: String,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: () -> Unit,
    onNavigate: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmployeeMoreBackground)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
    ) {
        // CONTENT
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        ) {
            // HEADER (selaras dengan Dashboard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rum Attire · Employee",
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmployeeMoreBrown
                )

                IconButton(onClick = onOpenNotifications) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifikasi),
                        contentDescription = "Notifikasi",
                        tint = EmployeeMoreBrown,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Lainnya",
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontFamily = FontFamily.Serif,
                color = EmployeeMoreBrown
            )

            Spacer(Modifier.height(3.dp))

            Text(
                text = "$name · Employee",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = EmployeeMoreMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(16.dp))

            // PROFILE CARD
            Surface(
                onClick = onOpenProfile,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF5C4336), Color(0xFF3A2820))
                            ),
                            RoundedCornerShape(18.dp)
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(EmployeeMoreGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = name.trim().firstOrNull()?.uppercase() ?: "E",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmployeeMoreBrown
                            )
                        }

                        Spacer(Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(3.dp))

                            Text(
                                text = email,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = Color(0xFFE5D9CC),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(5.dp))

                            Text(
                                text = "EMPLOYEE",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmployeeMoreGold
                            )
                        }

                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Buka profil",
                            tint = EmployeeMoreGold
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Pengaturan",
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = EmployeeMoreBrown
            )

            Spacer(Modifier.height(8.dp))

            // SETTINGS CARD
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, EmployeeMoreBorder)
            ) {
                Column {
                    EmployeeMoreRow(
                        title = "Profil",
                        subtitle = "Nama, email, dan kata sandi",
                        icon = {
                            Icon(Icons.Outlined.PersonOutline, contentDescription = null)
                        },
                        tint = Color(0xFF1E9E8F),
                        background = Color(0xFFDFF3EF),
                        onClick = onOpenProfile
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp),
                        color = EmployeeMoreBorder
                    )

                    EmployeeMoreRow(
                        title = "Notifikasi",
                        subtitle = "Riwayat dan pengingat",
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_notifikasi),
                                contentDescription = null
                            )
                        },
                        tint = Color(0xFFE8704A),
                        background = Color(0xFFFDE8DE),
                        onClick = onOpenNotifications
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp),
                        color = EmployeeMoreBorder
                    )

                    EmployeeMoreRow(
                        title = "Tentang Aplikasi",
                        subtitle = "Rum Attire Wedding · Versi 1.0.0",
                        icon = {
                            Icon(Icons.Outlined.Info, contentDescription = null)
                        },
                        tint = Color(0xFF7B61D9),
                        background = Color(0xFFECE7FB),
                        onClick = onOpenAbout
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // LOGOUT CARD
            Surface(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp),
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFF2C9CF))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFBE4E7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.ExitToApp,
                            contentDescription = null,
                            tint = EmployeeMoreRed
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keluar",
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmployeeMoreRed
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Akhiri sesi di perangkat ini",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = EmployeeMoreMuted
                        )
                    }

                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = EmployeeMoreMuted
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "R / A",
                modifier = Modifier.fillMaxWidth(),
                fontSize = 18.sp,
                fontFamily = FontFamily.Serif,
                color = EmployeeMoreGold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = "Rum Attire · Employee Workspace · v1.0.0",
                modifier = Modifier.fillMaxWidth(),
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = EmployeeMoreMuted,
                textAlign = TextAlign.Center
            )
        }

        // BOTTOM NAVIGATION (identik dengan Dashboard)
        EmployeeMoreBottomNavigation(
            selectedLabel = "Lainnya",
            onNavigate = onNavigate
        )
    }
}

// ============================================================
// BOTTOM NAVIGATION - disamakan dengan EmployeeDashboardScreen
// ============================================================

@Composable
private fun EmployeeMoreBottomNavigation(
    selectedLabel: String,
    onNavigate: (String) -> Unit
) {
    val tabs: List<Pair<String, Painter>> = listOf(
        "Tugas" to rememberVectorPainter(Icons.Outlined.CheckBox),
        "Pesanan" to painterResource(R.drawable.ic_pesanan),
        "Scan" to rememberVectorPainter(Icons.Outlined.QrCodeScanner),
        "Notifikasi" to painterResource(R.drawable.ic_notifikasi),
        "Lainnya" to painterResource(R.drawable.ic_menu)
    )

    Surface(color = EmployeeMorePaper) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                )
        ) {
            HorizontalDivider(color = EmployeeMoreBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (label, icon) ->
                    val selected = label == selectedLabel
                    val tint = if (selected) EmployeeMoreBrown else EmployeeMoreMuted

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onNavigate(label) }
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
                                    if (selected) EmployeeMoreTrack else Color.Transparent,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = icon,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = tint
                            )
                            Text(
                                text = label,
                                color = tint,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = if (selected) FontWeight.Bold
                                    else FontWeight.Normal
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// EMPLOYEE MORE MENU ROW
// ============================================================

@Composable
private fun EmployeeMoreRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    tint: Color,
    background: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(background),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalContentColor provides tint) {
                    icon()
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EmployeeMoreBrown
                )

                Spacer(Modifier.height(2.dp))

                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = EmployeeMoreMuted
                )
            }

            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = EmployeeMoreMuted
            )
        }
    }
}