package com.cinevault.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import org.json.JSONObject

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Plays one video (from the phone if saved, else streamed from the PC), remembers the position every 10 seconds and resumes next time. */
@Composable
fun PlayerScreen(movie: Movie, onClose: () -> Unit) {
    val cine = LocalCine.current
    val ctx = LocalContext.current
    val activity = ctx.findActivity()
    var error by remember { mutableStateOf<String?>(null) }
    val player = remember { ExoPlayer.Builder(ctx).build() }

    fun savePosition(atEnd: Boolean) {
        val posMs = player.currentPosition
        if (posMs <= 0L) return
        var seconds = (posMs / 1000L).toInt()
        if (atEnd) {
            val durMs = player.duration
            if (durMs > 0L && seconds > (durMs / 1000L) - 60L) seconds = 0      // finished: start from the beginning next time
        }
        if (!atEnd && seconds <= 0) return
        cine.library.saveProgress(movie.id, seconds, cine.session)
    }

    BackHandler { onClose() }

    DisposableEffect(movie.id) {
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller: WindowInsetsControllerCompat? =
            if (activity != null) WindowCompat.getInsetsController(activity.window, activity.window.decorView) else null
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        val local = cine.files.existingVideo(movie.id)
        val uri: Uri = if (local != null) Uri.fromFile(local) else Uri.parse(cine.session.streamUrl(movie.id))
        player.addListener(object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = "This video cannot be played: " + (e.message ?: "unknown error")
            }
        })
        player.setMediaItem(MediaItem.fromUri(uri))
        val resume = cine.library.progress[movie.id] ?: 0
        if (resume > 5) player.seekTo(resume * 1000L)
        player.prepare()
        player.playWhenReady = true
        cine.session.postQuiet("/api/view", JSONObject().put("id", movie.id))

        onDispose {
            savePosition(true)
            player.release()
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
            cine.library.refreshShelves()
        }
    }

    LaunchedEffect(movie.id) {
        while (true) {
            delay(10_000)
            if (error == null) savePosition(false)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .blockTouches()
    ) {
        AndroidView(
            factory = { c ->
                val exo = player
                PlayerView(c).apply {
                    this.player = exo
                    useController = true
                    keepScreenOn = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        val e = error
        if (e != null) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    e,
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 30.dp)
                )
                PrimaryButton("Close", modifier = Modifier.padding(top = 14.dp)) { onClose() }
            }
        }
        Box(
            Modifier
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            CircleIconBox(Modifier.clickable { onClose() }) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}
