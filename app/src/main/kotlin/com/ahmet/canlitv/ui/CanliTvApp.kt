package com.ahmet.canlitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.TestSamples
import com.ahmet.canlitv.data.StreamCheck
import com.ahmet.canlitv.model.ChannelStatuses
import com.ahmet.canlitv.model.CheckRecord
import com.ahmet.canlitv.model.Categories
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.Channels
import com.ahmet.canlitv.model.Library

internal enum class Screen(val title: String) {
    HOME("Ana Sayfa"),
    FAVORITES("Favoriler"),
    SEARCH("Kanal Ara"),
    SETTINGS("Ayarlar"),
    CATEGORY("Kategori"),
    DIAGNOSTICS("Yayın Tanılama"),
}

internal val categoryColors = listOf(
    Color(0xFF1F4E79), Color(0xFF7A2E2E), Color(0xFF1F6B45), Color(0xFF5B3A7E),
    Color(0xFF6E5320), Color(0xFF9A4F1C), Color(0xFF1C5D66), Color(0xFF3F4A5C),
)

internal fun categoryKey(id: String) = "category:$id"

@Composable
fun CanliTvApp(
    channels: List<Channel>,
    versionName: String,
    listNotice: String?,
    onRetry: () -> Unit,
    library: Library = Library(),
    onLibrary: (Library.() -> Library) -> Unit = {},
    statuses: Map<String, CheckRecord> = emptyMap(),
    onStatus: (String, CheckRecord) -> Unit = { _, _ -> },
    check: StreamCheck = remember { StreamCheck() },
) {
    val diagnostics = rememberDiagnostics(check)
    // Sonuç geç gelebilir; birleştirme her zaman güncel durumlarla yapılır.
    val currentStatuses by rememberUpdatedState(statuses)
    val currentOnStatus by rememberUpdatedState(onStatus)
    val onChecked: (String, CheckRecord) -> Unit = remember {
        { id, result -> currentOnStatus(id, ChannelStatuses.merge(currentStatuses[id], result)) }
    }
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var category by rememberSaveable { mutableStateOf("") }
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastCard by rememberSaveable { mutableStateOf("") }
    var menuFocused by remember { mutableStateOf(false) }
    val menuRequester = remember { FocusRequester() }
    val search = rememberSearchState()
    val homeScrolls = HomeScrolls(
        page = rememberScrollState(),
        favorites = rememberScrollState(),
        recents = rememberScrollState(),
        testPlayer = rememberScrollState(),
        testPages = rememberScrollState(),
        categories = rememberScrollState(),
        byCategory = Categories.all.associate { it.id to rememberScrollState() },
    )
    val categoryScroll = rememberSaveable(category, saver = ScrollState.Saver) { ScrollState(0) }
    val favoritesScroll = rememberScrollState()

    val inCategory = Categories.channelsIn(channels, category)
    val favorites = Channels.byIds(channels, library.favorites)
    val recents = Channels.byIds(channels, library.recents)

    val cards = CardActions(
        lastCard = lastCard,
        favoriteIds = library.favorites.toSet(),
        onFocused = { lastCard = it },
        onOpen = { openedId = it.id },
        onToggleFavorite = { channel -> onLibrary { toggleFavorite(channel.id) } },
        status = { ChannelStatuses.of(it, statuses[it.id]) },
    )

    val opened = openedId?.let { id ->
        (channels + TestSamples.player + TestSamples.pages).firstOrNull { it.id == id }
    }
    if (opened != null) {
        // Önceki/sonraki kanal, kanalın açıldığı listede gezer.
        val samples = TestSamples.player + TestSamples.pages
        val zapList = when {
            samples.any { it.id == opened.id } -> samples
            screen == Screen.FAVORITES && favorites.any { it.id == opened.id } -> favorites
            else -> Categories.channelsIn(channels, opened.categoryId)
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            PlayerScreen(
                opened,
                // Deneme kartları geçmişe yazılmaz.
                onWatched = { if (channels.any { it.id == opened.id }) onLibrary { watched(opened.id) } },
                onExit = { openedId = null },
                onStatus = { status, detail ->
                    if (channels.any { it.id == opened.id }) {
                        val key = ChannelStatuses.key(opened)
                        onStatus(opened.id, CheckRecord(status, System.currentTimeMillis(), detail, key))
                    }
                },
                onZap = if (Channels.neighbor(zapList, opened.id, 1) == null) {
                    null
                } else {
                    { step -> Channels.neighbor(zapList, opened.id, step)?.let { openedId = it.id } }
                },
            )
        }
        return
    }

    // Geri: alt ekrandan ana sayfaya, içerikten menüye, menüden çıkış.
    BackHandler(enabled = screen != Screen.HOME) {
        if (screen == Screen.CATEGORY) lastCard = categoryKey(category)
        screen = if (screen == Screen.DIAGNOSTICS) Screen.SETTINGS else Screen.HOME
    }
    // Dokunmatik kullanımda menü odağı yoktur; Geri uygulamadan çıkar.
    val usingKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    BackHandler(enabled = screen == Screen.HOME && !menuFocused && usingKeys) {
        menuRequester.requestFocus()
    }

    // İçeriğinde odaklanacak bir şey olmayan ekranlarda odak menüde kalır.
    val contentTakesFocus = when (screen) {
        Screen.HOME, Screen.SEARCH, Screen.DIAGNOSTICS -> true
        Screen.CATEGORY -> inCategory.isNotEmpty()
        Screen.FAVORITES -> favorites.isNotEmpty()
        Screen.SETTINGS -> false
    }
    LaunchedEffect(screen, contentTakesFocus) {
        withFrameNanos { }
        if (!contentTakesFocus && !menuFocused) runCatching { menuRequester.requestFocus() }
    }

    val menu: @Composable () -> Unit = {
        listOf(Screen.HOME, Screen.FAVORITES, Screen.SEARCH, Screen.SETTINGS).forEach { item ->
            AppButton(
                item.title,
                onClick = { screen = item },
                modifier = if (item == Screen.HOME) Modifier.focusRequester(menuRequester) else Modifier,
                selected = screen == item,
            )
        }
    }
    val menuModifier = Modifier.onFocusChanged { menuFocused = it.hasFocus }.focusGroup()

    val content: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            when (screen) {
                Screen.HOME -> Home(
                    channels = channels,
                    favorites = favorites,
                    recents = recents,
                    cards = cards,
                    scrolls = homeScrolls,
                    listNotice = listNotice,
                    onRetry = onRetry,
                    onClearRecents = { onLibrary { clearRecents() } },
                    onCategory = {
                        category = it
                        screen = Screen.CATEGORY
                    },
                )
                Screen.CATEGORY -> GridScreen(
                    title = Categories.all.firstOrNull { it.id == category }?.title.orEmpty(),
                    channels = inCategory,
                    keyPrefix = "ch",
                    empty = "Bu kategoride kanal bulunamadı. Geri ile dönün.",
                    cards = cards,
                    scroll = categoryScroll,
                )
                Screen.FAVORITES -> GridScreen(
                    title = Screen.FAVORITES.title,
                    channels = favorites,
                    keyPrefix = "fav",
                    empty = NO_FAVORITES,
                    cards = cards,
                    scroll = favoritesScroll,
                )
                Screen.SEARCH -> SearchScreen(channels, search, cards)
                Screen.SETTINGS -> SettingsScreen(
                    versionName,
                    library,
                    onClearRecents = { onLibrary { clearRecents() } },
                    onDiagnostics = { screen = Screen.DIAGNOSTICS },
                )
                Screen.DIAGNOSTICS -> DiagnosticsScreen(
                    channels = channels,
                    statuses = statuses,
                    diagnostics = diagnostics,
                    onChecked = onChecked,
                    onPlay = { openedId = it.id },
                )
            }
        }
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .onPreviewKeyEvent {
                    if (it.key == Key.Menu && it.type == KeyEventType.KeyUp) {
                        screen = Screen.SETTINGS
                        true
                    } else {
                        false
                    }
                },
        ) {
            val narrow = maxWidth < 600.dp
            // Geniş ve yüksek ekranda televizyon kenar payı bırakılır.
            val tv = !narrow && maxHeight >= 480.dp
            val padding = Modifier.padding(horizontal = if (tv) 40.dp else 8.dp, vertical = if (tv) 27.dp else 8.dp)
            if (narrow) {
                Column(Modifier.fillMaxSize().then(padding)) {
                    Row(
                        menuModifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) { menu() }
                    content(Modifier.fillMaxSize())
                }
            } else {
                Row(Modifier.fillMaxSize().then(padding)) {
                    Column(
                        menuModifier.width(160.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Canlı TV", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Resmî Yayınlar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        menu()
                    }
                    content(Modifier.fillMaxSize().padding(start = 8.dp))
                }
            }
        }
    }
}
