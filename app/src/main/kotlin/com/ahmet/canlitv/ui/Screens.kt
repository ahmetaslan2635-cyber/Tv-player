package com.ahmet.canlitv.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.TestSamples
import com.ahmet.canlitv.model.Categories
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.Library

internal const val NO_FAVORITES =
    "Henüz favori kanalınız yok. Bir kanal kartında kumandanın OK tuşunu basılı tutun veya yıldıza dokunun."

private const val CLEAR_KEY = "clear-history"

/** Kart gösteren her ekranın ortak davranışı. */
internal class CardActions(
    val lastCard: String,
    val favoriteIds: Set<String>,
    val onFocused: (String) -> Unit,
    val onOpen: (Channel) -> Unit,
    val onToggleFavorite: (Channel) -> Unit,
    val status: (Channel) -> ChannelStatus,
)

internal class HomeScrolls(
    val page: ScrollState,
    val favorites: ScrollState,
    val recents: ScrollState,
    val testPlayer: ScrollState,
    val testPages: ScrollState,
    val categories: ScrollState,
    val byCategory: Map<String, ScrollState>,
)

private class KeyHistory(var keys: List<String>)

/**
 * Kartlardan biri odaklanınca hatırlanır; ekrana dönünce aynı kart seçilir. Seçili kart
 * ekrandan kalkarsa (favoriden çıkarma, geçmişi silme, liste güncellemesi) odak komşusuna geçer.
 */
@Composable
internal fun rememberCardFocus(
    keys: List<String>,
    cards: CardActions,
    restoreOnStart: Boolean = true,
): (String) -> Modifier {
    val restore = remember { FocusRequester() }
    val history = remember { KeyHistory(keys) }
    val target = cards.lastCard.takeIf { it in keys } ?: keys.firstOrNull()

    LaunchedEffect(Unit) {
        if (!restoreOnStart) return@LaunchedEffect
        withFrameNanos { }
        runCatching { restore.requestFocus() }
    }
    LaunchedEffect(keys) {
        val before = history.keys
        history.keys = keys
        val lost = cards.lastCard
        val index = before.indexOf(lost)
        if (index < 0 || lost in keys) return@LaunchedEffect
        val next = before.drop(index + 1).firstOrNull { it in keys }
            ?: before.take(index).lastOrNull { it in keys }
            ?: return@LaunchedEffect
        cards.onFocused(next)
        withFrameNanos { }
        runCatching { restore.requestFocus() }
    }

    return { key ->
        (if (key == target) Modifier.focusRequester(restore) else Modifier)
            .onFocusChanged { if (it.isFocused) cards.onFocused(key) }
    }
}

@Composable
internal fun Home(
    channels: List<Channel>,
    favorites: List<Channel>,
    recents: List<Channel>,
    cards: CardActions,
    scrolls: HomeScrolls,
    listNotice: String?,
    onRetry: () -> Unit,
    onClearRecents: () -> Unit,
    onCategory: (String) -> Unit,
) {
    val rows = Categories.all.map { it to Categories.channelsIn(channels, it.id) }
    val keys = favorites.map { "fav:${it.id}" } +
        (if (recents.isEmpty()) emptyList() else listOf(CLEAR_KEY) + recents.map { "recent:${it.id}" }) +
        Categories.all.map { categoryKey(it.id) } +
        rows.flatMap { row -> row.second.map { "ch:${it.id}" } } +
        (TestSamples.player + TestSamples.pages).map { it.id }
    val focus = rememberCardFocus(keys, cards)

    Column(
        Modifier.fillMaxSize().verticalScroll(scrolls.page),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (listNotice != null) {
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(listNotice, color = MaterialTheme.colorScheme.primary)
                AppButton("Yeniden dene", onRetry)
            }
        }

        SectionTitle("Favoriler")
        if (favorites.isEmpty()) {
            Text(
                NO_FAVORITES,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                    .padding(16.dp),
            )
        } else {
            ChannelRow(favorites, "fav", scrolls.favorites, cards, focus)
        }

        if (recents.isNotEmpty()) {
            Row(
                Modifier.padding(end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("Son izlenenler")
                AppButton("Geçmişi temizle", onClearRecents, focus(CLEAR_KEY))
            }
            ChannelRow(recents, "recent", scrolls.recents, cards, focus)
        }

        SectionTitle("Kategoriler")
        CardRow(scrolls.categories) {
            Categories.all.forEachIndexed { index, item ->
                val color = categoryColors[index % categoryColors.size]
                AppCard(color, { onCategory(item.id) }, focus(categoryKey(item.id))) {
                    Text(item.title, style = MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center)
                }
            }
        }

        rows.forEach { (item, list) ->
            if (list.isNotEmpty()) {
                key(item.id) {
                    SectionTitle(item.title)
                    ChannelRow(list, "ch", scrolls.byCategory.getValue(item.id), cards, focus)
                }
            }
        }

        SectionTitle("Deneme: oynatıcı (gerçek kanal değil)")
        SampleRow(TestSamples.player, scrolls.testPlayer, cards, focus)
        SectionTitle("Deneme: web sayfası (gerçek kanal değil)")
        SampleRow(TestSamples.pages, scrolls.testPages, cards, focus)
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp, top = 8.dp))
}

@Composable
private fun CardRow(scroll: ScrollState, content: @Composable () -> Unit) {
    Row(
        // İç boşluk, büyüyen odak kartının kesilmesini önler.
        Modifier.horizontalScroll(scroll).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) { content() }
}

@Composable
private fun ChannelRow(
    list: List<Channel>,
    prefix: String,
    scroll: ScrollState,
    cards: CardActions,
    focus: (String) -> Modifier,
) {
    CardRow(scroll) {
        list.forEach { channel ->
            key(channel.id) { Card(channel, focus("$prefix:${channel.id}"), cards) }
        }
    }
}

@Composable
private fun SampleRow(list: List<Channel>, scroll: ScrollState, cards: CardActions, focus: (String) -> Modifier) {
    CardRow(scroll) {
        list.forEach { ChannelCard(it, cards.status(it), false, { cards.onOpen(it) }, null, focus(it.id)) }
    }
}

@Composable
private fun Card(channel: Channel, modifier: Modifier, cards: CardActions, width: Dp = 200.dp) {
    ChannelCard(
        channel = channel,
        status = cards.status(channel),
        favorite = channel.id in cards.favoriteIds,
        onClick = { cards.onOpen(channel) },
        onToggleFavorite = { cards.onToggleFavorite(channel) },
        modifier = modifier,
        width = width,
    )
}

/** Ekran genişliğine göre 1–6 sütunlu kart ızgarası. */
@Composable
internal fun ChannelGrid(list: List<Channel>, prefix: String, cards: CardActions, focus: (String) -> Modifier) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 20.dp
        val usable = maxWidth - 24.dp
        val fitting = ((usable + gap) / (170.dp + gap)).toInt()
        val columns = fitting.coerceIn(if (usable >= 280.dp) 2 else 1, 6)
        val width = minOf(200.dp, (usable - gap * (columns - 1)) / columns)
        Column {
            list.chunked(columns).forEach { row ->
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { channel ->
                        key(channel.id) { Card(channel, focus("$prefix:${channel.id}"), cards, width) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GridScreen(
    title: String,
    channels: List<Channel>,
    keyPrefix: String,
    empty: String,
    cards: CardActions,
    scroll: ScrollState,
) {
    val focus = rememberCardFocus(channels.map { "$keyPrefix:${it.id}" }, cards)
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 12.dp))
        if (channels.isEmpty()) {
            Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
        } else {
            ChannelGrid(channels, keyPrefix, cards, focus)
        }
    }
}

@Composable
internal fun SettingsScreen(
    versionName: String,
    library: Library,
    onClearRecents: () -> Unit,
    onDiagnostics: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(Screen.SETTINGS.title, style = MaterialTheme.typography.headlineMedium)
        Text("Sürüm $versionName")
        Text("Favori kanal: ${library.favorites.size}")
        Text(if (library.recents.isEmpty()) "İzleme geçmişi boş." else "Geçmişteki kanal: ${library.recents.size}")
        AppButton("Geçmişi temizle", onClearRecents)
        AppButton("Yayın Tanılama", onDiagnostics)
    }
}
