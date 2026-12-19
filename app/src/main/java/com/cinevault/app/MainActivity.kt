package com.cinevault.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        val cine = application as CineApp
        setContent {
            CompositionLocalProvider(LocalCine provides cine) {
                CineTheme {
                    // keep the screen on while movies are being saved on the phone
                    val downloading = cine.offline.running
                    DisposableEffect(downloading) {
                        if (downloading) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                    }
                    Box(Modifier.fillMaxSize().background(Theme.bg)) {
                        if (cine.session.signedIn) {
                            MainScreen()
                        } else {
                            AuthScreen()
                        }
                    }
                    LaunchedEffect(cine.session.token) {
                        if (cine.session.token.isEmpty()) cine.library.clear()
                    }
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val cine = LocalCine.current
    val nav = remember { Nav() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // load the list now and every time the app comes back to the front
    LaunchedEffect(Unit) { cine.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { cine.refresh() }
    }
    // while the app is open, look every minute for movies sent from the PC
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            cine.checkQueue()
        }
    }

    Box(Modifier.fillMaxSize().background(Theme.bg)) {
        Scaffold(
            containerColor = Theme.bg,
            bottomBar = {
                NavigationBar(containerColor = Theme.bar) {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Theme.accent,
                        selectedTextColor = Theme.accent,
                        unselectedIconColor = Theme.muted,
                        unselectedTextColor = Theme.muted,
                        indicatorColor = Theme.card
                    )
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 }, colors = colors,
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) }, label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 }, colors = colors,
                        icon = { Icon(Icons.Filled.Search, contentDescription = null) }, label = { Text("Search") }
                    )
                    NavigationBarItem(
                        selected = tab == 2, onClick = { tab = 2 }, colors = colors,
                        icon = { Icon(Icons.Filled.Favorite, contentDescription = null) }, label = { Text("My List") }
                    )
                    NavigationBarItem(
                        selected = tab == 3, onClick = { tab = 3 }, colors = colors,
                        icon = { Icon(Icons.Filled.Person, contentDescription = null) }, label = { Text("Account") }
                    )
                }
            }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (tab) {
                    0 -> HomeScreen(nav)
                    1 -> SearchScreen(nav)
                    2 -> MyListScreen(nav)
                    else -> AccountScreen(nav)
                }
            }
        }

        val card = nav.openCard
        if (card != null) {
            BackHandler { nav.openCard = null }
            DetailScreen(card, nav)
        }
        if (nav.showPass) {
            BackHandler { nav.showPass = false }
            PassScreen(nav)
        }
        val playing = nav.playing
        if (playing != null) {
            key(playing.id) {
                PlayerScreen(playing) { nav.playing = null }
            }
        }
    }
}
