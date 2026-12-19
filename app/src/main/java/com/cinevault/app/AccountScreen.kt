package com.cinevault.app

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AccountScreen(nav: Nav) {
    val cine = LocalCine.current
    val session = cine.session
    val library = cine.library
    val offline = cine.offline
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }

    val access = library.access
    val passText = when {
        !access.needsPass -> "Free (no pass needed)"
        access.active -> if (access.ends.isEmpty()) "Active" else "Active until " + prettyDate(access.ends)
        else -> "No active pass"
    }
    val playable = library.allMovies.filter { it.playable && it.available }
    val missing = playable.count { !offline.have.contains(it.id) }
    val cannotPlay = library.allMovies.count { !it.playable }

    fun downloadAll() {
        if (library.access.needsPass && !library.access.active) {
            nav.showPass = true
            return
        }
        offline.download(library.allMovies, session)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Account", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        if (session.sessionExpired) {
            Section {
                Text(
                    "The PC did not accept the saved sign-in. Your saved movies still play. Sign in again when the PC is open.",
                    color = Theme.muted, fontSize = 13.sp
                )
                PrimaryButton("Sign in again") { session.signOut() }
            }
        }

        Section {
            InfoRow("Name", session.name)
            InfoRow("User name", session.username)
            InfoRow("Pass", passText)
            if (access.needsPass) {
                PrimaryButton("Get a pass") { nav.showPass = true }
            }
        }

        Section {
            Text("Movies on this phone", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            InfoRow("Saved", "${offline.have.size} of ${playable.size} movies")
            InfoRow("Space used", Formatter.formatFileSize(ctx, offline.bytes))
            if (offline.running) {
                Text(
                    "${offline.currentTitle}  (${offline.done + 1} of ${offline.total})",
                    color = Color.White, fontSize = 13.sp
                )
                LinearProgressIndicator(
                    progress = { offline.fraction },
                    color = Theme.accent,
                    trackColor = Theme.line,
                    modifier = Modifier.fillMaxWidth()
                )
                PrimaryButton("Stop downloading", filled = false) { offline.stop() }
            } else {
                PrimaryButton(
                    "Download all movies to this phone",
                    enabled = !library.offline && missing > 0,
                    modifier = Modifier.fillMaxWidth()
                ) { downloadAll() }
            }
            val msg = offline.message
            if (msg != null && !offline.running) {
                Text(msg, color = Theme.muted, fontSize = 13.sp)
            }
            if (cannotPlay > 0) {
                Text(
                    "$cannotPlay movies are AVI or WMV files and cannot play on Android. Convert them to MP4 (H.264) to include them.",
                    color = Theme.muted, fontSize = 13.sp
                )
            }
            Text(
                "Do this on your home Wi-Fi with Vyrel Movie Store open on the PC. Keep this app open while it downloads (the screen stays on). Saved movies play without the PC.",
                color = Theme.muted, fontSize = 12.sp
            )
            if (offline.have.isNotEmpty() && !offline.running) {
                PrimaryButton("Delete all downloads", filled = false) { confirmDelete = true }
            }
        }

        Section {
            InfoRow("PC address", session.baseURL)
            PrimaryButton("Refresh movie list", filled = false) {
                scope.launch { cine.refresh() }
            }
        }

        PrimaryButton("Sign out", filled = false, modifier = Modifier.fillMaxWidth()) { session.signOut() }
        Spacer(Modifier.height(20.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all movies saved on this phone?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    offline.removeAll()
                    scope.launch { library.load(session) }
                }) { Text("Delete all downloads", color = Theme.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Color.White) }
            },
            containerColor = Theme.card,
            titleContentColor = Color.White
        )
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Theme.card, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        content()
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = Color.White, fontSize = 14.sp)
        Spacer(Modifier.padding(4.dp))
        Text(value, color = Theme.muted, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
    }
}

private fun prettyDate(iso: String): String {
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(iso) ?: return iso
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(d)
    } catch (e: Exception) {
        iso
    }
}
