package com.cinevault.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Home: a banner that slides through titles, then the shelves. */
@Composable
fun HomeScreen(nav: Nav) {
    val cine = LocalCine.current
    val library = cine.library
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            contentPadding = PaddingValues(bottom = 30.dp)
        ) {
            if (library.offline) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                            .fillMaxWidth()
                            .background(Theme.card, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Theme.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "PC not reachable. Showing the movies saved on this phone.",
                            color = Theme.gold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            item {
                if (library.hero.isNotEmpty()) {
                    key(library.hero.joinToString(",") { it.id }) {
                        HeroBanner(library.hero) { nav.openCard = it }
                    }
                } else {
                    Text(
                        "VYREL MOVIE STORE",
                        color = Theme.accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp)
                    )
                }
            }
            items(library.shelves, key = { it.id }) { shelf ->
                ShelfRow(shelf) { nav.openCard = it }
            }
        }

        if (!library.loaded) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val e = library.error
                if (e != null) {
                    Text(
                        e,
                        color = Theme.muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 30.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Try again") { scope.launch { cine.refresh() } }
                } else {
                    CircularProgressIndicator(color = Theme.accent)
                }
            }
        } else if (library.shelves.isEmpty()) {
            Text(
                if (library.offline)
                    "No movies are saved on this phone yet. On your home Wi-Fi open Account and press Download all movies."
                else
                    "No movies yet. Add movies in Vyrel Movie Store on the PC.",
                color = Theme.muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(30.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeroBanner(cards: List<Card>, onOpen: (Card) -> Unit) {
    val pager = rememberPagerState(pageCount = { cards.size })
    LaunchedEffect(cards.size) {
        if (cards.size > 1) {
            while (true) {
                delay(8000)
                pager.animateScrollToPage((pager.currentPage + 1) % cards.size)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(460.dp)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            HeroSlide(cards[page], onOpen)
        }
        if (cards.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (i in cards.indices) {
                    Box(
                        Modifier
                            .size(if (i == pager.currentPage) 8.dp else 6.dp)
                            .background(if (i == pager.currentPage) Color.White else Color.White.copy(alpha = 0.35f), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun HeroSlide(card: Card, onOpen: (Card) -> Unit) {
    val info = remember(card.id) {
        val parts = ArrayList<String>()
        if (card.year > 0) parts.add(card.year.toString())
        if (card.isSeries) {
            parts.add("${card.episodes.size} episodes")
        } else if (card.movie.durationText.isNotEmpty()) {
            parts.add(card.movie.durationText)
        }
        val g = card.movie.genreList.take(2)
        if (g.isNotEmpty()) parts.add(g.joinToString(", "))
        parts.joinToString(" · ")
    }
    Box(
        Modifier
            .fillMaxSize()
            .clickable { onOpen(card) }
    ) {
        CoverImage(card, true, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Theme.bg)))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (card.vj.isNotEmpty()) VjBadge(card.vj)
            Text(
                card.title,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (card.rating > 0) RatingBadge(card.rating)
                Text(info, color = Theme.muted, fontSize = 13.sp)
            }
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .background(Theme.accent, RoundedCornerShape(8.dp))
                    .clickable { onOpen(card) }
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Play", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Search by title, genre or VJ, with genre and VJ filters. */
@Composable
fun SearchScreen(nav: Nav) {
    val library = LocalCine.current.library
    var query by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var vj by remember { mutableStateOf("") }
    var genreMenu by remember { mutableStateOf(false) }
    var vjMenu by remember { mutableStateOf(false) }

    val results = library.cards.filter { c ->
        var ok = true
        if (query.isNotEmpty()) {
            val hit = c.title.contains(query, ignoreCase = true) ||
                c.genres.contains(query, ignoreCase = true) ||
                c.vj.contains(query, ignoreCase = true)
            if (!hit) ok = false
        }
        if (ok && genre.isNotEmpty() && !c.movie.genreList.contains(genre)) ok = false
        if (ok && vj.isNotEmpty()) {
            if (vj == library.nonTranslatedName) {
                if (c.vj.isNotEmpty()) ok = false
            } else if (c.vj != vj) {
                ok = false
            }
        }
        ok
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(110.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Search", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Title, genre or VJ") },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box {
                        FilterChipButton(if (genre.isEmpty()) "All genres" else genre) { genreMenu = true }
                        DropdownMenu(expanded = genreMenu, onDismissRequest = { genreMenu = false }) {
                            DropdownMenuItem(text = { Text("All genres") }, onClick = { genre = ""; genreMenu = false })
                            for (g in library.genres) {
                                DropdownMenuItem(text = { Text(g) }, onClick = { genre = g; genreMenu = false })
                            }
                        }
                    }
                    Box {
                        FilterChipButton(if (vj.isEmpty()) "All VJs" else vj) { vjMenu = true }
                        DropdownMenu(expanded = vjMenu, onDismissRequest = { vjMenu = false }) {
                            DropdownMenuItem(text = { Text("All VJs") }, onClick = { vj = ""; vjMenu = false })
                            for (v in library.vjs) {
                                DropdownMenuItem(text = { Text(v) }, onClick = { vj = v; vjMenu = false })
                            }
                            DropdownMenuItem(
                                text = { Text(library.nonTranslatedName) },
                                onClick = { vj = library.nonTranslatedName; vjMenu = false }
                            )
                        }
                    }
                }
            }
        }
        items(results, key = { it.id }) { c ->
            PosterCard(c, width = 110.dp) { nav.openCard = c }
        }
        if (results.isEmpty() && library.loaded) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Nothing found.", color = Theme.muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun FilterChipButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Theme.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun MyListScreen(nav: Nav) {
    val library = LocalCine.current.library
    val mine = library.cards.filter { library.isInList(it) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(110.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("My List", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        }
        if (mine.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Your list is empty. Open a movie and press My List.", color = Theme.muted, fontSize = 13.sp)
            }
        }
        items(mine, key = { it.id }) { c ->
            PosterCard(c, width = 110.dp) { nav.openCard = c }
        }
    }
}

/** Stops taps from reaching the screen underneath an overlay. */
fun Modifier.blockTouches(): Modifier = this.pointerInput(Unit) { detectTapGestures { } }
