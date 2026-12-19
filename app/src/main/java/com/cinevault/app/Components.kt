package com.cinevault.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Locale

val LocalCine = compositionLocalOf<CineApp> { error("CineApp missing") }

/** What is open on top of the tabs: a movie page, the pass screen, the player. */
class Nav {
    var openCard by mutableStateOf<Card?>(null)
    var playing by mutableStateOf<Movie?>(null)
    var showPass by mutableStateOf(false)
}

/** A coloured cover with the title, for a movie that has no picture. */
@Composable
fun CoverPlaceholder(title: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(Theme.coverColor(title), Theme.bar))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(10.dp)
        )
    }
}

/** The poster (or wide banner picture) of a card: the copy saved on the phone, else from the PC. */
@Composable
fun CoverImage(card: Card, wide: Boolean, modifier: Modifier = Modifier) {
    val cine = LocalCine.current
    val wideArt = card.wideArt
    val art = card.art
    val pictureId: Int? = if (wide && wideArt != null) wideArt.id else if (art.hasPoster) art.id else null
    val pictureIsWide = wide && wideArt != null
    Box(modifier.clipToBounds()) {
        CoverPlaceholder(card.title, Modifier.fillMaxSize())
        if (pictureId != null) {
            val local = cine.files.imageFile(pictureId, pictureIsWide)
            val model: Any = if (local.exists()) local else cine.session.imageUrl(pictureId, pictureIsWide)
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun VjBadge(name: String) {
    Box(
        modifier = Modifier
            .widthIn(max = 110.dp)
            .background(Theme.vjColor(name), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = name,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RatingBadge(rating: Double) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = Theme.gold, modifier = Modifier.size(10.dp))
        Spacer(Modifier.width(2.dp))
        Text(
            text = String.format(Locale.US, "%.1f", rating),
            color = Theme.gold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** A poster card as on the PC shelves: VJ badge, rating, title, year (or seasons). */
@Composable
fun PosterCard(card: Card, width: Dp = 124.dp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(width)
                .height(width * 1.5f)
                .clip(RoundedCornerShape(8.dp))
        ) {
            CoverImage(card, false, Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (card.vj.isNotEmpty()) VjBadge(card.vj) else Spacer(Modifier.width(1.dp))
                    if (card.rating > 0) RatingBadge(card.rating)
                }
                if (card.newEpisodes > 0) {
                    Box(
                        modifier = Modifier
                            .background(Theme.accent, RoundedCornerShape(50))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text("NEW EPISODES", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                    }
                } else {
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = card.title,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = card.subtitle,
            color = Theme.muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A horizontal row of poster cards with a title. */
@Composable
fun ShelfRow(shelf: Shelf, onOpen: (Card) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = shelf.title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(shelf.cards, key = { it.id }) { c ->
                PosterCard(c) { onOpen(c) }
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (filled) Theme.accent else Theme.card,
            contentColor = Color.White,
            disabledContainerColor = if (filled) Theme.accent.copy(alpha = 0.4f) else Theme.card.copy(alpha = 0.5f),
            disabledContentColor = Color.White.copy(alpha = 0.6f)
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
        modifier = modifier
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CircleIconBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .size(40.dp)
            .background(Color.Black.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
