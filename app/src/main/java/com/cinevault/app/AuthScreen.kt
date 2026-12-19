package com.cinevault.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val CardColor = Color(20, 23, 26)
private val FieldColor = Color(12, 15, 18)

/** First screen: a desk lamp with a swinging pull-string, then the PC address and the Vyrel Movie Store sign-in in a rounded card. */
@Composable
fun AuthScreen() {
    val cine = LocalCine.current
    val session = cine.session
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("cinevault", Context.MODE_PRIVATE) }

    var accentArgb by remember { mutableIntStateOf(prefs.getInt("lamp_accent", LampPalette.presets[0].toArgb())) }
    val acc = Color(accentArgb)
    fun setAccent(c: Color) {
        accentArgb = c.toArgb()
        prefs.edit().putInt("lamp_accent", accentArgb).apply()
    }

    var address by rememberSaveable { mutableStateOf(session.baseURL) }
    var username by rememberSaveable { mutableStateOf(session.username) }
    var password by rememberSaveable { mutableStateOf("") }
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var registering by rememberSaveable { mutableStateOf(false) }
    var showPass by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun submit() {
        message = null
        busy = true
        val isNew = registering
        scope.launch {
            try {
                if (isNew) {
                    session.register(address, fullName, username, password, phone)
                } else {
                    session.login(address, username, password)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Could not sign in."
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Theme.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        // ---------- the lamp ----------
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        ) {
            LampScene(accent = acc, modifier = Modifier.fillMaxSize())

            // fade into the page where the lamp area ends
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(Brush.verticalGradient(listOf(Theme.bg.copy(alpha = 0f), Theme.bg)))
            )

            Column(modifier = Modifier.padding(start = 20.dp, top = 10.dp)) {
                Text("VYREL MOVIE STORE", color = Color(236, 236, 240), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Movie Library", color = Theme.muted, fontSize = 12.sp)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    "LIGHT COLOUR",
                    color = Color(128, 128, 128),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (c in LampPalette.presets) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { setAccent(c) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(c))
                            if (LampPalette.same(c, acc)) {
                                Box(modifier = Modifier.size(30.dp).border(2.dp, Color.White, CircleShape))
                            }
                        }
                    }
                    var isCustom = true
                    for (c in LampPalette.presets) {
                        if (LampPalette.same(c, acc)) isCustom = false
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { showPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(33, 34, 40))
                                .border(if (isCustom) 2.5.dp else 1.dp, if (isCustom) acc else Color(77, 77, 85), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = Color(230, 230, 235), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // ---------- the card ----------
        val cardShape = RoundedCornerShape(18.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 40.dp)
                .fillMaxWidth()
                .clip(cardShape)
                .background(CardColor)
                .border(1.2.dp, acc.copy(alpha = 0.65f), cardShape)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("VYREL MOVIE STORE", color = acc, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                if (registering) "Create account" else "Welcome",
                color = Color.White,
                fontSize = 32.sp,
                fontFamily = FontFamily.Serif
            )
            Text(
                if (registering) "It is free and takes a few seconds." else "Sign in to continue watching.",
                color = Theme.muted,
                fontSize = 13.sp
            )

            LoginField("PC ADDRESS", address, { address = it }, "192.168.1.20:8750", acc, keyboardType = KeyboardType.Uri)
            Text(
                "On the PC: open Vyrel Movie Store, press the iPhone button (it also works for Android) and type the address it shows.",
                color = Theme.muted,
                fontSize = 11.sp
            )

            if (registering) {
                LoginField("YOUR NAME", fullName, { fullName = it }, "Your full name", acc)
                LoginField(
                    "MOBILE MONEY NUMBER (OPTIONAL)", phone, { phone = it }, "0772 123456", acc,
                    keyboardType = KeyboardType.Phone
                )
            }
            LoginField("USERNAME", username, { username = it }, "Enter username", acc)
            LoginField(
                "PASSWORD", password, { password = it }, "Enter password", acc,
                secret = true, show = showPass, keyboardType = KeyboardType.Password
            )
            Text(
                if (showPass) "Hide password" else "Show password",
                color = Theme.muted,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.End)
                    .clickable { showPass = !showPass }
            )

            val m = message
            if (m != null) {
                Text(m, color = Theme.danger, fontSize = 13.sp)
            }

            Button(
                onClick = { submit() },
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = acc,
                    contentColor = LampPalette.textOn(acc),
                    disabledContainerColor = Color(64, 66, 72),
                    disabledContentColor = Color(150, 152, 162)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(color = LampPalette.textOn(acc), modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Box(modifier = Modifier.size(10.dp))
                }
                Text(if (registering) "Create account" else "Sign in", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Text(
                if (registering) "Already have an account? Sign in" else "New here? Create an account",
                color = acc,
                fontSize = 14.sp,
                modifier = Modifier.clickable {
                    registering = !registering
                    message = null
                }
            )
        }
    }

    if (showPicker) {
        ColorPickDialog(
            start = acc,
            onPick = { c ->
                setAccent(c)
                showPicker = false
            },
            onCancel = { showPicker = false }
        )
    }
}

@Composable
private fun LoginField(
    title: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    acc: Color,
    secret: Boolean = false,
    show: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = Color(153, 153, 153), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text(placeholder, color = Theme.muted.copy(alpha = 0.7f)) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            visualTransformation = if (secret && !show) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = FieldColor,
                unfocusedContainerColor = FieldColor,
                focusedBorderColor = acc,
                unfocusedBorderColor = Color(50, 52, 58),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = acc
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Any other light colour: three sliders (red, green, blue) and a preview. */
@Composable
private fun ColorPickDialog(start: Color, onPick: (Color) -> Unit, onCancel: () -> Unit) {
    var r by remember { mutableFloatStateOf(start.red) }
    var g by remember { mutableFloatStateOf(start.green) }
    var b by remember { mutableFloatStateOf(start.blue) }
    val chosen = Color(r, g, b)
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Theme.card,
        titleContentColor = Color.White,
        textContentColor = Theme.muted,
        title = { Text("Light colour") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(chosen)
                )
                Text("Red")
                Slider(value = r, onValueChange = { r = it }, colors = SliderDefaults.colors(thumbColor = chosen, activeTrackColor = chosen))
                Text("Green")
                Slider(value = g, onValueChange = { g = it }, colors = SliderDefaults.colors(thumbColor = chosen, activeTrackColor = chosen))
                Text("Blue")
                Slider(value = b, onValueChange = { b = it }, colors = SliderDefaults.colors(thumbColor = chosen, activeTrackColor = chosen))
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(chosen) }) { Text("Use this colour", color = chosen) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel", color = Theme.muted) }
        }
    )
}
