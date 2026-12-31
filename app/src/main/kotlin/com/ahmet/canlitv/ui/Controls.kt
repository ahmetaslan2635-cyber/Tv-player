package com.ahmet.canlitv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.PlayTarget
import com.ahmet.canlitv.model.PlaybackPolicy

/*
 * `androidx.tv.material3` içindeki Card ve Button yalnız kumanda tuşlarını dinler; telefonda
 * dokunmaya tepki vermez. Buradaki bileşenler ikisini de karşılar.
 */

private val okKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

private class Press {
    var down = false
    var long = false
}

/** OK/dokunma: [onClick]. OK'a veya parmağı basılı tutma: [onLongClick]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.pressable(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val press = remember { Press() }
    return this
        .onPreviewKeyEvent { event ->
            if (event.key !in okKeys) return@onPreviewKeyEvent false
            when (event.type) {
                KeyEventType.KeyDown -> {
                    if (event.nativeKeyEvent.repeatCount == 0) {
                        press.down = true
                        press.long = false
                    } else if (press.down && !press.long && onLongClick != null) {
                        press.long = true
                        onLongClick()
                    }
                }
                // Basma bu öğede başlamadıysa (ekran yeni açıldıysa) tıklama sayılmaz.
                KeyEventType.KeyUp -> {
                    if (press.down && !press.long) onClick()
                    press.down = false
                }
            }
            true
        }
        .combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick)
}

@Composable
fun AppButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        focused -> Color.White to Color.Black
        selected -> colors.primary to colors.onPrimary
        else -> colors.surfaceVariant to colors.onSurface
    }
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                val scale = if (focused) 1.08f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(24.dp))
            .background(container)
            .pressable(onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
fun AppCard(
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 200.dp,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                val scale = if (focused) 1.1f else 1f
                scaleX = scale
                scaleY = scale
            }
            .size(width = width, height = 120.dp)
            .clip(shape)
            .background(color)
            // Kalın beyaz çerçeve uzaktan seçilir.
            .border(if (focused) 4.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
            .pressable(onClick, onLongClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/** Kanal kartı. [onToggleFavorite] null ise (deneme kartları) favori özelliği yoktur. */
@Composable
fun ChannelCard(
    channel: Channel,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)?,
    modifier: Modifier = Modifier,
    width: Dp = 200.dp,
) {
    val initials = channel.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
    val color = categoryColors[channel.id.hashCode().mod(categoryColors.size)]
    Box {
        AppCard(MaterialTheme.colorScheme.surfaceVariant, onClick, modifier, width, onToggleFavorite) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ChannelLogo(channel.logoUrl, initials, color)
                Text(
                    channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    when (PlaybackPolicy.resolve(channel)) {
                        is PlayTarget.Stream, is PlayTarget.InAppPage -> "Uygulamada açılır"
                        is PlayTarget.ExternalPage -> "Resmî kaynakta açılır"
                        PlayTarget.Blocked -> "Açılamaz"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onToggleFavorite != null) {
            FavoriteStar(channel.name, favorite, onToggleFavorite, Modifier.align(Alignment.TopEnd))
        }
    }
}

/** Parmakla dokunulan yıldız. Kumandada fazladan durak olmasın diye odaklanmaz (OK'a basılı tutulur). */
@Composable
private fun FavoriteStar(name: String, favorite: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val toggle by rememberUpdatedState(onToggle)
    Box(
        modifier
            .width(40.dp)
            .height(40.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (favorite) "$name favorilerden çıkar" else "$name favorilere ekle"
                onClick {
                    toggle()
                    true
                }
            }
            .pointerInput(Unit) { detectTapGestures { toggle() } },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (favorite) "★" else "☆",
            style = MaterialTheme.typography.titleLarge,
            color = if (favorite) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
