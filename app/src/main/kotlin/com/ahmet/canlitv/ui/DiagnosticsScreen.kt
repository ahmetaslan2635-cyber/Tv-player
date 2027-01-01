package com.ahmet.canlitv.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.data.CheckRun
import com.ahmet.canlitv.data.StreamCheck
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.ChannelStatuses
import com.ahmet.canlitv.model.CheckRecord
import com.ahmet.canlitv.model.StatusTone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun toneColor(tone: StatusTone): Color = when (tone) {
    StatusTone.GREEN -> Color(0xFF4CAF50)
    StatusTone.YELLOW -> Color(0xFFFFC107)
    StatusTone.RED -> Color(0xFFFF6B6B)
    StatusTone.GREY -> Color(0xFF9E9E9E)
}

private enum class StatusFilter(val title: String, val matches: (ChannelStatus) -> Boolean) {
    ALL("Tümü", { true }),
    WORKING("Çalışan", { it == ChannelStatus.VERIFIED_PLAYABLE }),
    FAILING("Çalışmayan", {
        it == ChannelStatus.TEMPORARILY_OFFLINE || it == ChannelStatus.NO_STREAM_AVAILABLE ||
            it == ChannelStatus.ACCESS_RESTRICTED
    }),
    UNCHECKED("Doğrulanmayan", { it == ChannelStatus.UNVERIFIED || it == ChannelStatus.EMBED_ONLY }),
}

/** Arka planda süren denetim. Ekranlar arasında gezerken devam eder. */
internal class Diagnostics(private val check: StreamCheck) {
    var remaining by mutableStateOf(0)
        private set
    private val main = Handler(Looper.getMainLooper())
    private var runs = mutableListOf<CheckRun>()
    private var generation = 0

    fun start(channels: List<Channel>, onResult: (String, CheckRecord) -> Unit) {
        val current = generation
        remaining += channels.size
        val run = CheckRun(check)
        runs += run
        run.start(channels) { channel, record ->
            main.post {
                if (current != generation) return@post
                remaining--
                onResult(channel.id, record)
            }
        }
    }

    fun cancel() {
        generation++
        runs.forEach { it.cancel() }
        runs = mutableListOf()
        remaining = 0
    }
}

@Composable
internal fun rememberDiagnostics(check: StreamCheck): Diagnostics {
    val diagnostics = remember { Diagnostics(check) }
    DisposableEffect(diagnostics) { onDispose { diagnostics.cancel() } }
    return diagnostics
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiagnosticsScreen(
    channels: List<Channel>,
    statuses: Map<String, CheckRecord>,
    diagnostics: Diagnostics,
    onStatus: (String, CheckRecord) -> Unit,
    onPlay: (Channel) -> Unit,
) {
    var filter by remember { mutableStateOf(StatusFilter.ALL) }
    val record by rememberUpdatedState(onStatus)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    val rows = channels.map { it to ChannelStatuses.of(it, statuses[it.id]) }
    val time = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Yayın Tanılama", style = MaterialTheme.typography.headlineMedium)
        Text(
            StatusFilter.entries.drop(1).joinToString(" · ") { f -> "${f.title}: ${rows.count { f.matches(it.second) }}" },
        )
        Text(
            "Denetim, sunucunun yanıt verip vermediğine bakar. YouTube ve yayıncı sayfaları yalnız " +
                "oynatılarak doğrulanır.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                if (diagnostics.remaining > 0) "Denetimi durdur" else "Tüm kanalları denetle",
                {
                    if (diagnostics.remaining > 0) {
                        diagnostics.cancel()
                    } else {
                        diagnostics.start(channels) { id, result -> record(id, result) }
                    }
                },
                Modifier.focusRequester(first),
            )
            StatusFilter.entries.forEach { item ->
                AppButton(item.title, { filter = item }, selected = filter == item)
            }
        }
        if (diagnostics.remaining > 0) Text("Denetleniyor… kalan: ${diagnostics.remaining}")

        rows.filter { filter.matches(it.second) }.forEach { (channel, status) ->
            key(channel.id) {
                val last = statuses[channel.id]?.takeIf { it.key == ChannelStatuses.key(channel) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${channel.name} — ${status.label}", color = toneColor(status.tone))
                    Text(
                        if (last == null) {
                            "Henüz denetlenmedi"
                        } else {
                            "Son denetim: ${time.format(Date(last.checkedAt))}" +
                                if (last.detail.isEmpty()) "" else " · ${last.detail}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppButton("Denetle: ${channel.name}", {
                            diagnostics.start(listOf(channel)) { id, result -> record(id, result) }
                        })
                        AppButton("Oynat: ${channel.name}", { onPlay(channel) })
                    }
                }
            }
        }
    }
}
