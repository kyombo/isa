package com.cinevault.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A movie or a series: banner, buttons, description and (for a series) seasons and episodes. */
@Composable
fun DetailScreen(card: Card, nav: Nav) {
    val cine = LocalCine.current
    val library = cine.library
    val offline = cine.offline
    val session = cine.session

    val playTarget: Movie = run {
        if (!card.isSeries) {
            card.movie
        } else {
            var found: Movie? = null
            for (ep in card.episodes) {
                val s = library.progress[ep.id] ?: 0
                if (s >= 30 && !library.isFinished(ep, s)) {
                    found = ep
                    break
                }
            }
            found ?: card.episodes.firstOrNull() ?: card.movie
        }
    }

    var season by remember(card.id) { mutableStateOf(playTarget.season) }
    var notice by remember { mutableStateOf<String?>(null) }

    val seconds = library.progress[playTarget.id] ?: 0
    val resume = seconds >= 30 && !library.isFinished(playTarget, seconds)
    var playLabel = if (resume) "Resume" else "Play"
    if (card.isSeries) playLabel += " S${playTarget.season} E${playTarget.episode}"

    val info = run {
        val parts = ArrayList<String>()
        if (card.year > 0) parts.add(card.year.toString())
        if (card.isSeries) {
            parts.add(card.subtitle)
        } else if (card.movie.durationText.isNotEmpty()) {
            parts.add(card.movie.durationText)
        }
        val g = card.movie.genres.trim()
        if (g.isNotEmpty()) parts.add(g)
        parts.joinToString(" · ")
    }

    val all: List<Movie> = if (card.isSeries) card.episodes else listOf(card.movie)
    val playableTargets = all.filter { it.playable }
    val savedCount = playableTargets.count { offline.have.contains(it.id) }

    fun play(m: Movie) {
        if (library.access.needsPass && !library.access.active) {
            nav.showPass = true
            return
        }
        if (!m.playable) {
            val kind = if (m.ext.isEmpty()) "This file" else "A .${m.ext.uppercase()} file"
            notice = "$kind cannot be played on an Android phone. It plays MP4, M4V, MOV, MKV and WEBM videos."
            return
        }
        if (library.offline && !offline.have.contains(m.id)) {
            notice = "This movie is not saved on your phone and the PC is not reachable. Connect to your home Wi-Fi to watch it or download it."
            return
        }
        nav.playing = m
    }

    fun startDownload() {
        if (library.access.needsPass && !library.access.active) {
            nav.showPass = true
            return
        }
        offline.download(playableTargets, session)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Theme.bg)
            .blockTouches()
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(260.dp)) {
                CoverImage(card, true, Modifier.fillMaxSize())
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Theme.bg)))
                )
            }
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (card.vj.isNotEmpty()) VjBadge(card.vj)
                Text(card.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (card.rating > 0) RatingBadge(card.rating)
                    Text(info, color = Theme.muted, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTextButton(
                        icon = { Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp)) },
                        text = playLabel,
                        filled = true
                    ) { play(playTarget) }
                    val inList = library.isInList(card)
                    IconTextButton(
                        icon = {
                            if (inList) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            else Text("+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        },
                        text = if (inList) "In My List" else "My List",
                        filled = false
                    ) { library.toggleList(card, session) }
                }

                // download row
                if (playableTargets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (offline.running) {
                            Text(
                                "Downloading ${offline.currentTitle} (${offline.done + 1} of ${offline.total})",
                                color = Theme.muted, fontSize = 13.sp
                            )
                            LinearProgressIndicator(
                                progress = { offline.fraction },
                                color = Theme.accent,
                                trackColor = Theme.card,
                                modifier = Modifier.fillMaxWidth()
                            )
                            PrimaryButton("Stop", filled = false) { offline.stop() }
                        } else if (savedCount == playableTargets.size) {
                            IconTextButton(
                                icon = { Icon(Icons.Filled.CheckCircle, null, tint = Theme.gold, modifier = Modifier.size(20.dp)) },
                                text = "Saved on phone - tap to remove",
                                filled = false
                            ) { offline.remove(playableTargets.map { it.id }) }
                        } else if (library.offline) {
                            Text(
                                "Connect to your home Wi-Fi and open Vyrel Movie Store to download this.",
                                color = Theme.muted, fontSize = 13.sp
                            )
                        } else {
                            IconTextButton(
                                icon = { Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(22.dp)) },
                                text = if (card.isSeries) "Download all episodes" else "Download to phone",
                                filled = false
                            ) { startDownload() }
                        }
                        if (card.isSeries && savedCount > 0 && savedCount < playableTargets.size && !offline.running) {
                            Text(
                                "$savedCount of ${playableTargets.size} episodes saved on this phone",
                                color = Theme.muted, fontSize = 12.sp
                            )
                        }
                        val msg = offline.message
                        if (msg != null && !offline.running) {
                            Text(msg, color = Theme.muted, fontSize = 12.sp)
                        }
                    }
                }

                if (card.desc.isNotEmpty()) {
                    Text(card.desc, color = Theme.soft, fontSize = 14.sp)
                }

                if (card.isSeries) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (card.seasons.size > 1) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (s in card.seasons) {
                                    Box(
                                        Modifier
                                            .background(if (s == season) Theme.accent else Theme.card, RoundedCornerShape(50))
                                            .clickable { season = s }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text("Season $s", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        } else {
                            Text("Episodes", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        for (ep in card.episodes.filter { it.season == season }) {
                            EpisodeRow(ep) { play(ep) }
                        }
                    }
                }
            }
        }

        // back button
        Box(
            Modifier
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            CircleIconBox(Modifier.clickable { nav.openCard = null }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }

    val n = notice
    if (n != null) {
        AlertDialog(
            onDismissRequest = { notice = null },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK", color = Theme.accent) } },
            title = { Text("Vyrel Movie Store") },
            text = { Text(n) },
            containerColor = Theme.card,
            titleContentColor = Color.White,
            textContentColor = Theme.soft
        )
    }
}

@Composable
fun IconTextButton(icon: @Composable () -> Unit, text: String, filled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(if (filled) Theme.accent else Theme.card, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EpisodeRow(movie: Movie, onClick: () -> Unit) {
    val cine = LocalCine.current
    val s = cine.library.progress[movie.id] ?: 0
    val fraction = if (movie.minutes <= 0 || s <= 0) 0f else minOf(1f, s.toFloat() / (movie.minutes * 60).toFloat())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(Theme.card.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            Modifier.size(44.dp).background(Theme.card, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("E${movie.episode}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Episode ${movie.episode}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (movie.durationText.isNotEmpty()) {
                Text(movie.durationText, color = Theme.muted, fontSize = 12.sp)
            }
            if (fraction > 0f) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = Theme.accent,
                    trackColor = Theme.line,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (cine.offline.have.contains(movie.id)) {
            Icon(Icons.Filled.CheckCircle, null, tint = Theme.gold, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        if (movie.playable) {
            Icon(Icons.Filled.PlayArrow, null, tint = Theme.accent, modifier = Modifier.size(28.dp))
        } else {
            Icon(Icons.Filled.Warning, null, tint = Theme.muted, modifier = Modifier.size(24.dp))
        }
    }
}
