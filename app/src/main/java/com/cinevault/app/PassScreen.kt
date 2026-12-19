package com.cinevault.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

private fun money(n: Int): String = "UGX " + NumberFormat.getIntegerInstance(Locale.US).format(n.toLong())

/** Pick a pass and send a Mobile Money payment request (the administrator approves it on the PC). */
@Composable
fun PassScreen(nav: Nav) {
    val cine = LocalCine.current
    val session = cine.session
    val library = cine.library
    val scope = rememberCoroutineScope()

    var data by remember { mutableStateOf<PlansResult?>(null) }
    var phone by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf<PayResult?>(null) }

    LaunchedEffect(Unit) {
        try {
            val d = PlansResult.from(session.getJson("/api/plans"))
            data = d
            if (phone.isEmpty()) phone = d.phone
            library.access = d.access
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            message = e.message ?: "Could not load the passes."
        }
    }

    fun pay() {
        message = null
        busy = true
        val plan = chosen
        val number = phone
        scope.launch {
            try {
                val o = session.postJson("/api/pay", JSONObject().put("plan", plan).put("phone", number))
                done = PayResult.from(o)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "The payment request failed."
            }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Theme.bg)
            .blockTouches()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Get a pass", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            TextButton(onClick = { nav.showPass = false }) { Text("Close", color = Theme.accent) }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val d = data
            val finished = done
            if (finished != null) {
                Text("Request sent", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Send ${money(finished.amount)} by Mobile Money to ${finished.payTo}. Use the reference below. Your pass is added as soon as the payment is confirmed.",
                    color = Theme.soft, fontSize = 14.sp
                )
                Text(finished.reference, color = Theme.gold, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                PrimaryButton("Done") {
                    scope.launch {
                        library.load(session)
                        nav.showPass = false
                    }
                }
            } else if (d != null) {
                Text("A pass lets you watch on your phone and on the PC.", color = Theme.muted, fontSize = 14.sp)
                if (d.waiting) {
                    Text(
                        "We already have your payment request. Your pass is added as soon as the payment is confirmed.",
                        color = Theme.gold, fontSize = 14.sp
                    )
                }
                for (p in d.plans) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Theme.card, RoundedCornerShape(10.dp))
                            .clickable { chosen = p.name }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(p.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(p.caption, color = Theme.muted, fontSize = 12.sp)
                        }
                        Text(money(p.price), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        RadioButton(
                            selected = chosen == p.name,
                            onClick = { chosen = p.name },
                            colors = RadioButtonDefaults.colors(selectedColor = Theme.accent, unselectedColor = Theme.muted)
                        )
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Your Mobile Money number (MTN or Airtel)") },
                    placeholder = { Text("0772 123456") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                val m = message
                if (m != null) Text(m, color = Theme.danger, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (busy) CircularProgressIndicator(color = Theme.accent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    PrimaryButton(
                        "Send payment request",
                        enabled = !busy && chosen.isNotEmpty() && !d.waiting,
                        modifier = Modifier.weight(1f)
                    ) { pay() }
                }
            } else {
                val m = message
                if (m != null) {
                    Text(m, color = Theme.muted, fontSize = 14.sp)
                } else {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Theme.accent)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
