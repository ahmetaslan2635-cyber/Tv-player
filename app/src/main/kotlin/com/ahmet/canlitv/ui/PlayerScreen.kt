package com.ahmet.canlitv.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.player.LivePlayer
import com.ahmet.canlitv.player.PlayerState
import kotlinx.coroutines.delay

private const val HIDE_AFTER_MS = 5_000L

@Composable
fun PlayerScreen(name: String, sources: List<Source>, onWatched: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<PlayerState>(PlayerState.Loading) }
    val player = remember(sources) { LivePlayer(context, sources) { state = it } }
    var controls by remember { mutableStateOf(true) }
    var presses by remember { mutableIntStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    val mainButton = remember { FocusRequester() }
    val failed = state as? PlayerState.Failed

    // Ekrandan çıkınca veya uygulama arka plana geçince oynatıcı ve bağlantılar kapanır.
    val lifecycle = (context as ComponentActivity).lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) player.start()
            if (event == Lifecycle.Event.ON_STOP) player.release()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }

    // Görüntü gerçekten başlayınca bir kez geçmişe yazılır.
    val watched by rememberUpdatedState(onWatched)
    val started = remember(sources) { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state == PlayerState.Playing && !started.value) {
            started.value = true
            watched()
        }
    }

    LaunchedEffect(failed != null) { if (failed != null) controls = true }
    LaunchedEffect(controls, presses, state) {
        if (controls && state == PlayerState.Playing) {
            delay(HIDE_AFTER_MS)
            controls = false
        }
    }
    LaunchedEffect(controls, failed != null) {
        withFrameNanos { }
        runCatching { if (controls) mainButton.requestFocus() else rootFocus.requestFocus() }
    }

    BackHandler {
        if (controls && state == PlayerState.Playing) controls = false else onExit()
    }

    fun toggle() = if (state == PlayerState.Paused) player.play() else player.pause()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                val up = event.type == KeyEventType.KeyUp
                when {
                    event.key == Key.Back -> false
                    event.key == Key.MediaPlayPause -> {
                        if (up) {
                            toggle()
                            controls = true
                        }
                        true
                    }
                    !controls -> {
                        // Gizli kontrolleri herhangi bir tuş geri getirir.
                        if (up) controls = true
                        true
                    }
                    else -> {
                        if (up) presses++
                        false
                    }
                }
            }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        AndroidView(
            factory = { player.createView(it) },
            update = { it.keepScreenOn = state == PlayerState.Playing || state == PlayerState.Loading },
            modifier = Modifier.fillMaxSize(),
        )

        // Dokunmatik ekranda görüntüye dokunmak kontrolleri açıp kapatır.
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { controls = !controls } })

        if (state == PlayerState.Loading) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Spinner()
                Text("Yayın yükleniyor…", color = Color.White, modifier = Modifier.padding(top = 16.dp))
            }
        }

        if (failed != null) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Yayın oynatılamıyor", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(failed.message, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            }
        }

        if (controls) {
            Text(
                name,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Color(0xB0000000))
                    .padding(horizontal = 48.dp, vertical = 27.dp),
            )
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xB0000000))
                    .padding(horizontal = 48.dp, vertical = 27.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            ) {
                if (failed == null) {
                    AppButton(
                        if (state == PlayerState.Paused) "Oynat" else "Duraklat",
                        { toggle() },
                        Modifier.focusRequester(mainButton),
                    )
                }
                AppButton(
                    "Yeniden dene",
                    { player.retry() },
                    if (failed != null) Modifier.focusRequester(mainButton) else Modifier,
                )
                AppButton("Geri", onExit)
            }
        }
    }
}

@Composable
private fun Spinner() {
    val angle by rememberInfiniteTransition(label = "spinner").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "angle",
    )
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(56.dp)) {
        drawArc(color, angle, 270f, useCenter = false, style = Stroke(6.dp.toPx()))
    }
}
