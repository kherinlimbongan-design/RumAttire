package com.example.rumattire

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Palet warna Rum Attire.
private val Cream = Color(0xFFFCF9F3)
private val Gold = Color(0xFFC4A46A)
private val Brown = Color(0xFF3E2B23)
private val BrownMuted = Color(0xFF7E6B60)
private val HintColor = Color(0xFF8D7C72)
private val Overlay = Color(0xCC2E1F17)
private val FieldBorder = Color(0xFFD9CFC4)

private val AtelierColors = lightColorScheme(
    primary = Brown,
    onPrimary = Cream,
    secondary = Gold,
    background = Cream,
    onBackground = Brown,
    surface = Color.White,
    onSurface = Brown,
    outline = HintColor
)

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onLoginClick: (email: String, password: String, rememberMe: Boolean) -> Unit,
    onForgotPasswordClick: () -> Unit = {},
    onRegisterClick: () -> Unit = {},
    initialEmail: String = "",
    submitting: Boolean = false
) {
    MaterialTheme(colorScheme = AtelierColors) {
        var email by rememberSaveable(initialEmail) {
            mutableStateOf(initialEmail)
        }
        var password by rememberSaveable {
            mutableStateOf("")
        }
        var showPassword by rememberSaveable {
            mutableStateOf(false)
        }
        var rememberMe by rememberSaveable {
            mutableStateOf(true)
        }

        val focusManager = LocalFocusManager.current

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Cream)
        ) {
            // Latar atas dengan lapisan gelap.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.bg_login_2),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Overlay)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 32.dp, bottom = 24.dp)
            ) {
                // Identitas merek.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "R / A",
                        fontSize = 28.sp,
                        fontFamily = FontFamily.Serif,
                        color = Gold
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .height(28.dp)
                            .width(1.dp)
                            .background(Gold.copy(alpha = 0.33f))
                    )
                    Text(
                        text = "Rum Attire",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = Cream
                    )
                }

                Spacer(Modifier.height(28.dp))

                Text(
                    text = "AKSES SISTEM RUM ATTIRE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.10.em,
                    color = Gold
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Selamat datang\nkembali",
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    color = Cream
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Kelola atelier dengan setiap detail terjaga.",
                    fontSize = 14.sp,
                    color = Cream
                )

                Spacer(Modifier.height(38.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 4.dp
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Masuk ke akun Anda",
                            fontSize = 25.sp,
                            fontFamily = FontFamily.Serif,
                            color = Brown
                        )

                        Spacer(Modifier.height(20.dp))

                        Text(
                            text = "Email",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown
                        )
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text("Masukkan email", color = HintColor)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    focusManager.moveFocus(FocusDirection.Down)
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors()
                        )

                        Spacer(Modifier.height(16.dp))

                        Text(
                            text = "Kata sandi",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brown
                        )
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text("Masukkan kata sandi", color = HintColor)
                            },
                            singleLine = true,
                            visualTransformation = if (showPassword) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (email.isNotBlank() && password.isNotBlank() && !submitting) {
                                        onLoginClick(email.trim(), password, rememberMe)
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors()
                        )

                        TextButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(
                                text = if (showPassword) {
                                    "Sembunyikan kata sandi"
                                } else {
                                    "Tampilkan kata sandi"
                                },
                                fontSize = 12.sp,
                                color = BrownMuted
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = { rememberMe = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Brown
                                    )
                                )
                                Text(
                                    text = "Ingat saya",
                                    fontSize = 12.sp,
                                    color = BrownMuted
                                )
                            }
                            TextButton(
                                onClick = onForgotPasswordClick,
                                enabled = !submitting
                            ) {
                                Text(
                                    text = "Lupa kata sandi?",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Brown
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onLoginClick(email.trim(), password, rememberMe)
                            },
                            enabled = !submitting && email.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Brown,
                                contentColor = Cream
                            )
                        ) {
                            Text(
                                text = if (submitting) "Memeriksa akun..." else "Masuk",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Gunakan email dan kata sandi akun yang sudah terdaftar.",
                    fontSize = 12.sp,
                    color = BrownMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                TextButton(
                    onClick = onRegisterClick,
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Belum punya akun karyawan? Daftar",
                        color = Brown
                    )
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brown,
    unfocusedBorderColor = FieldBorder,
    focusedTextColor = Brown,
    unfocusedTextColor = Brown,
    cursorColor = Brown,
    focusedContainerColor = Cream,
    unfocusedContainerColor = Cream
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun LoginScreenPreview() {
    MaterialTheme {
        LoginScreen(
            onLoginClick = { _, _, _ -> }
        )
    }
}
