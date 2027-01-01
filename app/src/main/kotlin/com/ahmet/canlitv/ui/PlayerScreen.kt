package com.ahmet.canlitv.ui

import android.content.res.Configuration
import android.content.pm.ActivityInfo
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.ChannelStatuses
import com.ahmet.canlitv.model.PlayError
import com.ahmet.canlitv.model.PlayOption
import com.ahmet.canlitv.model.PlaybackPolicy
import com.ahmet.canlitv.model.Qualities
import com.ahmet.canlitv.player.LivePlayer
import com.ahmet.canlitv.player.PlaybackEngine
import com.ahmet.canlitv.player.PlayerState
import com.ahmet.canlitv.player.StreamInfo
import com.ahmet.canlitv.player.WebPagePlayer
import com.ahmet.canlitv.player.YouTubePlayer
import kotlinx.coroutines.delay

private const val HIDE_AFTER_MS = 5_000L
internal const val PLAYER_ROOT = "player"
private val bar = Color(0xB0000000)

/** Bir kanalın bir kaynağı için açık oynatıcı. */
private class Session {
    var engine: PlaybackEngine? = null
    var state by mutableStateOf<PlayerState>(PlayerState.Loading)
    var info by mutableStateOf(StreamInfo())
    var quality by mutableStateOf<Int?>(null)
}

private fun sourceLabel(option: PlayOption?): String = when (option) {
    is PlayOption.Direct -> "Doğrudan yayın"
    is PlayOption.YouTube -> "YouTube resmî oynatıcısı"
    is PlayOption.Web -> "Resmî web sayfası (doğrudan yayın değil)"
    null -> "Yayın yok"
}

private fun switchLabel(option: PlayOption): String = when (option) {
    is PlayOption.Direct -> "Doğrudan yayın"
    is PlayOption.YouTube -> "YouTube'dan izle"
    is PlayOption.Web -> "Resmî yayın sayfasını aç"
}

/**
 * Uygulama içi oynatıcı. Kanal hangi yolla açılırsa açılsın (doğrudan yayın, YouTube gömülü
 * oynatıcısı, resmî sayfa) uygulamadan çıkılmaz. Aynı anda yalnız bir oynatıcı yaşar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    channel: Channel,
    onWatched: () -> Unit,
    onExit: () -> Unit,
    onZap: ((Int) -> Unit)?,
    onStatus: (ChannelStatus, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val options = remember(channel) { PlaybackPolicy.options(channel) }
    var optionIndex by remember(channel.id) { mutableIntStateOf(0) }
    val option = options.getOrNull(optionIndex) ?: options.firstOrNull()

    var controls by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var browsing by remember(channel.id, option) { mutableStateOf(false) }
    var presses by remember { mutableIntStateOf(0) }
    // "Tekrar dene" oynatıcıyı baştan kurar.
    var attempt by remember(channel.id) { mutableIntStateOf(0) }
    var pageChosen by remember(channel.id) { mutableStateOf(false) }
    // Yayıncı sayfası, liste açıkça izin vermiyorsa yalnız kullanıcı seçince açılır.
    val gated = option is PlayOption.Web && !option.openInApp && !pageChosen
    val isWeb = option is PlayOption.Web && !gated

    val session = remember(channel.id, option, gated, attempt) {
        Session().also { session ->
            val onState: (PlayerState) -> Unit = { session.state = it }
            val onTap = { controls = if (option is PlayOption.Web) true else !controls }
            session.engine = when (option) {
                is PlayOption.Direct -> LivePlayer(context, option.sources, onState) { session.info = it }
                is PlayOption.YouTube -> YouTubePlayer(context, option.ref, onState, onTap)
                is PlayOption.Web -> if (gated) null else WebPagePlayer(context, option.url, onState, onTap)
                null -> null
            }
            session.engine?.setMuted(muted)
        }
    }
    val engine = session.engine
    val state = session.state
    val failure = when {
        gated -> "Bu kanal uygulamanın oynatıcısında açılamıyor. Yalnız yayıncının resmî sayfasından izlenebilir."
        engine == null -> PlaybackPolicy.unavailableReason(channel)
        state is PlayerState.Failed -> state.error.message
        else -> null
    }

    // Ekrandan çıkınca, kanal değişince veya uygulama arka plana geçince oynatıcı ve sesi kapanır.
    val lifecycle = activity.lifecycle
    DisposableEffect(session, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) session.engine?.start()
            if (event == Lifecycle.Event.ON_STOP) session.engine?.release()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            session.engine?.release()
        }
    }

    // Tam ekran: sistem çubukları gizlenir; çıkışta geri gelir ve ekran yönü serbest kalır.
    val view: View = LocalView.current
    DisposableEffect(Unit) {
        val bars = WindowCompat.getInsetsController(activity.window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            view.keepScreenOn = false
        }
    }
    LaunchedEffect(state) {
        view.keepScreenOn =
            state == PlayerState.Playing || state == PlayerState.Loading || state == PlayerState.Page
    }

    val configuration = LocalConfiguration.current
    val television =
        configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION

    fun toggleFullscreen() {
        fullscreen = !fullscreen
        if (fullscreen) controls = false
        if (!television) {
            activity.requestedOrientation = if (fullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Bir uygulama içi kaynak açılmazsa sıradaki denenir; yayıncı sayfasına kendiliğinden geçilmez.
    val report by rememberUpdatedState(onStatus)
    LaunchedEffect(session, state) {
        if (state is PlayerState.Failed) {
            val next = options.getOrNull(optionIndex + 1)
            val error = state.error
            if (option !is PlayOption.Web && next != null && next !is PlayOption.Web &&
                error.kind != PlayError.Kind.NO_INTERNET
            ) {
                optionIndex++
            } else if (option !is PlayOption.Web || options.all { it is PlayOption.Web }) {
                ChannelStatuses.from(error)?.let { report(it, error.message) }
            }
        } else if (state == PlayerState.Playing && option !is PlayOption.Web) {
            report(ChannelStatus.VERIFIED_PLAYABLE, "Bu cihazda oynatıldı")
        }
    }

    val pageIndex = options.indexOfFirst { it is PlayOption.Web }
    fun openPage() {
        pageChosen = true
        optionIndex = pageIndex
    }
    fun tryAgain() {
        if (option !is PlayOption.Web) optionIndex = 0
        attempt++
    }

    // Görüntü gerçekten açılınca kanal geçmişe yazılır.
    val watched by rememberUpdatedState(onWatched)
    val started = remember(channel.id) { mutableStateOf(false) }
    LaunchedEffect(session, state) {
        if ((state == PlayerState.Playing || state == PlayerState.Page) && !started.value) {
            started.value = true
            watched()
        }
    }

    val rootFocus = remember { FocusRequester() }
    val mainButton = remember { FocusRequester() }
    var buttonsFocused by remember { mutableStateOf(false) }
    val canPause = engine?.canPause == true && failure == null
    val failed = failure != null

    LaunchedEffect(failure != null) { if (failure != null) controls = true }
    LaunchedEffect(controls, presses, state, session) {
        if (controls && state == PlayerState.Playing) {
            delay(HIDE_AFTER_MS)
            controls = false
        }
    }
    LaunchedEffect(controls, failure != null, session, session.info, browsing) {
        withFrameNanos { }
        if (browsing) return@LaunchedEffect
        runCatching {
            if (!controls) rootFocus.requestFocus() else if (!buttonsFocused) mainButton.requestFocus()
        }
    }

    fun stopBrowsing() {
        browsing = false
        (engine as? WebPagePlayer)?.setBrowsing(false)
        controls = true
    }

    BackHandler {
        val web = engine as? WebPagePlayer
        when {
            web?.isFullscreen == true -> web.exitFullscreen()
            browsing -> stopBrowsing()
            controls && state == PlayerState.Playing -> controls = false
            !controls && isWeb && failure == null -> {
                controls = true
                if (fullscreen) toggleFullscreen()
            }
            else -> onExit()
        }
    }

    fun togglePlay() {
        if (state == PlayerState.Paused) engine?.play() else engine?.pause()
    }

    val density = LocalDensity.current
    var topHeight by remember { mutableIntStateOf(0) }
    var bottomHeight by remember { mutableIntStateOf(0) }
    // YouTube oynatıcısının ve web sayfasının üstüne hiçbir şey bindirilmez; görüntü daraltılır.
    val reserve = controls && (option is PlayOption.YouTube || isWeb)
    val compact = configuration.screenHeightDp < 480
    val edge = if (configuration.screenWidthDp < 600 || compact) 12.dp else 48.dp
    val vertical = if (compact) 6.dp else 20.dp

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .testTag(PLAYER_ROOT)
            .onPreviewKeyEvent { event ->
                val up = event.type == KeyEventType.KeyUp
                fun onUp(action: () -> Unit): Boolean {
                    if (up) action()
                    return true
                }
                when {
                    event.key == Key.Back -> false
                    event.key == Key.ChannelUp || event.key == Key.MediaNext -> onUp { onZap?.invoke(1) }
                    event.key == Key.ChannelDown || event.key == Key.MediaPrevious -> onUp { onZap?.invoke(-1) }
                    event.key == Key.MediaPlayPause -> onUp {
                        togglePlay()
                        controls = true
                    }
                    // Sayfada gezinirken tuşlar sayfanındır.
                    browsing -> false
                    // Gizli kontrolleri herhangi bir tuş geri getirir.
                    !controls -> onUp { controls = true }
                    else -> {
                        if (up) presses++
                        false
                    }
                }
            }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        val videoModifier = with(density) {
            Modifier
                .fillMaxSize()
                .padding(
                    top = if (reserve) topHeight.toDp() else 0.dp,
                    bottom = if (reserve) bottomHeight.toDp() else 0.dp,
                )
        }
        if (engine != null) {
            key(session) {
                AndroidView(factory = { engine.createView(it) }, modifier = videoModifier)
            }
        }

        // Kendi görüntümüzde dokunmak kontrolleri açıp kapatır (gömülü oynatıcılarda görünümün kendisi bildirir).
        if (option is PlayOption.Direct || failure != null) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { controls = !controls } })
        }

        if (state == PlayerState.Loading && failure == null && option is PlayOption.Direct) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Spinner(56)
                Text("Yayın yükleniyor…", color = Color.White, modifier = Modifier.padding(top = 16.dp))
            }
        }

        if (failure != null) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = edge),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Yayın oynatılamıyor", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(failure, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            }
        }

        if (controls) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .onSizeChanged { topHeight = it.height }
                    .background(bar)
                    .padding(horizontal = edge, vertical = vertical),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val initials =
                    channel.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
                ChannelLogo(channel.logoUrl, initials, categoryColors[channel.id.hashCode().mod(categoryColors.size)])
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val status = if (state == PlayerState.Loading && failure == null) " · Yükleniyor…" else ""
                    Text(sourceLabel(option) + status, style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
                if (state == PlayerState.Loading && failure == null) Spinner(24)
            }

            FlowRow(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { bottomHeight = it.height }
                    .background(bar)
                    .padding(horizontal = edge, vertical = vertical)
                    .onFocusChanged { buttonsFocused = it.hasFocus }
                    .focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val main = Modifier.focusRequester(mainButton)
                val canRetry = failed && engine != null
                if (canPause) {
                    AppButton(if (state == PlayerState.Paused) "Oynat" else "Duraklat", { togglePlay() }, main)
                }
                if (canRetry) AppButton("Tekrar dene", { tryAgain() }, main)
                if (failed) {
                    AppButton("Kanal listesine dön", onExit, if (canRetry) Modifier else main)
                    if (pageIndex >= 0 && (gated || option !is PlayOption.Web)) {
                        AppButton("Resmî yayın sayfasını aç", { openPage() })
                    }
                } else if (engine != null) {
                    AppButton("Yeniden bağlan", { engine.retry() }, if (canPause) Modifier else main)
                }
                if (onZap != null) {
                    AppButton("Önceki kanal", { onZap(-1) })
                    AppButton("Sonraki kanal", { onZap(1) })
                }
                if (engine?.canMute == true) {
                    AppButton(if (muted) "Sesi aç" else "Sesi kapat", {
                        muted = !muted
                        engine.setMuted(muted)
                    })
                }
                if (failure == null && !isWeb && session.info.live && engine != null) {
                    AppButton("Canlıya dön", { engine.goLive() })
                }
                if (failure == null && session.info.heights.size > 1) {
                    AppButton("Kalite: ${session.quality?.let { "${it}p" } ?: "Otomatik"}", {
                        session.quality = Qualities.next(session.quality, session.info.heights)
                        engine?.selectQuality(session.quality)
                    })
                }
                if (failure == null) {
                    AppButton(if (fullscreen) "Küçült" else "Tam ekran", { toggleFullscreen() })
                }
                if (isWeb && failure == null) {
                    AppButton("Sayfada gezin", {
                        browsing = true
                        controls = false
                        (engine as? WebPagePlayer)?.setBrowsing(true)
                    })
                }
                if (options.size > 1 && !failed) {
                    // Aynı türdeki yedek kaynaklar kendiliğinden denenir; düğme yalnız türü değiştirir.
                    val next = options.indices
                        .map { (optionIndex + 1 + it) % options.size }
                        .firstOrNull { options[it].javaClass != option?.javaClass }
                    if (next != null) {
                        AppButton(switchLabel(options[next]), {
                            pageChosen = options[next] is PlayOption.Web
                            optionIndex = next
                        })
                    }
                }
                if (!failed) AppButton("Çıkış", onExit)
            }
        }
    }
}

@Composable
private fun Spinner(size: Int) {
    val angle by rememberInfiniteTransition(label = "spinner").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "angle",
    )
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(size.dp)) {
        drawArc(color, angle, 270f, useCenter = false, style = Stroke((size / 9f).dp.toPx()))
    }
}
