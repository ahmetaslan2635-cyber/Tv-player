package com.ahmet.canlitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.TestSamples
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.PlayTarget
import com.ahmet.canlitv.model.PlaybackPolicy

private enum class Screen(val title: String) {
    HOME("Ana Sayfa"),
    SEARCH("Kanal Ara"),
    SETTINGS("Ayarlar"),
    CATEGORY("Kategori"),
}

private val categories = listOf(
    "Ulusal" to Color(0xFF1F4E79),
    "Haber" to Color(0xFF7A2E2E),
    "Spor" to Color(0xFF1F6B45),
    "Müzik" to Color(0xFF5B3A7E),
    "Belgesel ve Kültür" to Color(0xFF6E5320),
    "Çocuk" to Color(0xFF9A4F1C),
    "Uluslararası" to Color(0xFF1C5D66),
    "Yerel" to Color(0xFF3F4A5C),
)

private val placeholderColors = categories.map { it.second }

@Composable
fun CanliTvApp(channels: List<Channel>, versionName: String) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var category by rememberSaveable { mutableStateOf("") }
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastCard by rememberSaveable { mutableStateOf(TestSamples.player.first().id) }
    var menuFocused by remember { mutableStateOf(false) }
    val menuRequester = remember { FocusRequester() }
    val scrolls = HomeScrolls(
        page = rememberScrollState(),
        channels = rememberScrollState(),
        officialPages = rememberScrollState(),
        testPlayer = rememberScrollState(),
        testPages = rememberScrollState(),
        categories = rememberScrollState(),
    )

    val opened = openedId?.let { id ->
        (channels + TestSamples.player + TestSamples.pages).firstOrNull { it.id == id }
    }
    if (opened != null) {
        OpenedChannel(opened) { openedId = null }
        return
    }

    // Geri: alt ekrandan ana sayfaya, içerikten menüye, menüden çıkış.
    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
    BackHandler(enabled = screen == Screen.HOME && !menuFocused) {
        menuRequester.requestFocus()
    }

    // Alt ekrana geçince odaklı kart kaybolur; odağı menüye al.
    LaunchedEffect(screen) {
        withFrameNanos { }
        if (screen != Screen.HOME && !menuFocused) menuRequester.requestFocus()
    }

    Row(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent {
                if (it.key == Key.Menu && it.type == KeyEventType.KeyUp) {
                    screen = Screen.SETTINGS
                    true
                } else {
                    false
                }
            }
            // Televizyonların kenar kırpmasına karşı güvenli alan.
            .padding(horizontal = 40.dp, vertical = 27.dp),
    ) {
        Column(
            Modifier
                .width(160.dp)
                .fillMaxHeight()
                .onFocusChanged { menuFocused = it.hasFocus }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Canlı TV", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text("Resmî Yayınlar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(Screen.HOME, Screen.SEARCH, Screen.SETTINGS).forEach { item ->
                Button(
                    onClick = { screen = item },
                    modifier = if (item == Screen.HOME) Modifier.focusRequester(menuRequester) else Modifier,
                ) {
                    Text(item.title)
                }
            }
        }

        Box(Modifier.fillMaxSize().padding(start = 16.dp)) {
            when (screen) {
                Screen.HOME -> Home(
                    channels = channels,
                    lastCard = lastCard,
                    scrolls = scrolls,
                    onCardFocused = { lastCard = it },
                    onChannel = { openedId = it.id },
                    onCategory = {
                        category = it
                        screen = Screen.CATEGORY
                    },
                )
                Screen.CATEGORY -> Message(category, "Bu kategoride henüz kanal yok. Geri tuşuyla dönün.")
                Screen.SEARCH -> Message(screen.title, "Kanal arama sonraki aşamada eklenecek.")
                Screen.SETTINGS -> Message(screen.title, "Sürüm $versionName")
            }
        }
    }
}

@Composable
private fun OpenedChannel(channel: Channel, onExit: () -> Unit) {
    when (val target = PlaybackPolicy.resolve(channel)) {
        is PlayTarget.Stream -> PlayerScreen(channel.name, target.sources, onExit)
        is PlayTarget.InAppPage -> WebPageScreen(channel.name, target.url, onExit)
        is PlayTarget.ExternalPage -> NoticeScreen(
            channel.name,
            "Bu yayın uygulama içinde oynatılamıyor. Resmî sayfasını televizyonun tarayıcısında açabilirsiniz.",
            target.url,
            onExit,
        )
        PlayTarget.Blocked -> NoticeScreen(
            channel.name,
            "Bu kaynağın yayın izni doğrulanmadığı için oynatma başlatılmadı.",
            onExit = onExit,
        )
    }
}

private class HomeScrolls(
    val page: ScrollState,
    val channels: ScrollState,
    val officialPages: ScrollState,
    val testPlayer: ScrollState,
    val testPages: ScrollState,
    val categories: ScrollState,
)

@Composable
private fun Home(
    channels: List<Channel>,
    lastCard: String,
    scrolls: HomeScrolls,
    onCardFocused: (String) -> Unit,
    onChannel: (Channel) -> Unit,
    onCategory: (String) -> Unit,
) {
    val restore = remember { FocusRequester() }

    // Ana sayfa açılınca (oynatıcıdan dönüşte de) odak son karta gelir.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { restore.requestFocus() }
    }

    fun cardModifier(key: String): Modifier =
        (if (key == lastCard) Modifier.focusRequester(restore) else Modifier)
            .onFocusChanged { if (it.isFocused) onCardFocused(key) }

    val (streams, officialPages) = channels.partition {
        val target = PlaybackPolicy.resolve(it)
        target is PlayTarget.Stream || target is PlayTarget.InAppPage
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scrolls.page),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (channels.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Text("Henüz kanal eklenmedi", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Kanallar, yayın izinleri doğrulandıkça sonraki aşamalarda eklenecek. " +
                        "Şimdilik aşağıdaki deneme kartlarıyla oynatıcıyı test edebilirsiniz.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        @Composable
        fun channelRow(title: String, list: List<Channel>, scroll: ScrollState) {
            if (list.isEmpty()) return
            Section(title, scroll) {
                list.forEach { channel ->
                    ChannelCard(channel, cardModifier(channel.id)) { onChannel(channel) }
                }
            }
        }

        channelRow("Kanallar", streams, scrolls.channels)
        channelRow("Resmî canlı yayın sayfaları", officialPages, scrolls.officialPages)
        channelRow("Deneme: oynatıcı (gerçek kanal değil)", TestSamples.player, scrolls.testPlayer)
        channelRow("Deneme: resmî sayfa (gerçek kanal değil)", TestSamples.pages, scrolls.testPages)

        Section("Kategoriler", scrolls.categories) {
            categories.forEach { (name, color) ->
                TvCard(cardModifier("category:$name"), color, { onCategory(name) }) {
                    Text(name, style = MaterialTheme.typography.titleLarge, color = Color.White, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, scroll: ScrollState, content: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp, top = 8.dp))
        Row(
            // İç boşluk, büyüyen odak kartının kesilmesini önler.
            Modifier.horizontalScroll(scroll).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            content()
        }
    }
}

/** Logo yerine adın baş harfleri; aynı kanal hep aynı rengi alır. */
@Composable
private fun ChannelCard(channel: Channel, modifier: Modifier, onClick: () -> Unit) {
    val initials = channel.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
    val color = placeholderColors[channel.id.hashCode().mod(placeholderColors.size)]
    TvCard(modifier, MaterialTheme.colorScheme.surfaceVariant, onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                Text(initials, style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Text(
                channel.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun TvCard(modifier: Modifier, color: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.size(width = 200.dp, height = 120.dp),
        colors = CardDefaults.colors(containerColor = color, focusedContainerColor = color),
        scale = CardDefaults.scale(focusedScale = 1.1f),
        // Kalın beyaz çerçeve uzaktan seçilir.
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(4.dp, Color.White))),
    ) {
        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun Message(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
    }
}
