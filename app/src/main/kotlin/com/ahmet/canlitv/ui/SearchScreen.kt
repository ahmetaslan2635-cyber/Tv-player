package com.ahmet.canlitv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.model.Categories
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.Channels

internal const val SEARCH_FIELD = "search-field"

/** Kanaldan dönünce sorgu ve filtre yerinde kalsın diye ekranın dışında tutulur. */
@Stable
internal class SearchState(query: androidx.compose.runtime.MutableState<TextFieldValue>, category: androidx.compose.runtime.MutableState<String?>) {
    var query by query
    var category by category
}

@Composable
internal fun rememberSearchState(): SearchState {
    val query = rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val category = rememberSaveable { mutableStateOf<String?>(null) }
    return remember { SearchState(query, category) }
}

@Composable
internal fun SearchScreen(channels: List<Channel>, state: SearchState, cards: CardActions) {
    val results = Channels.search(channels, state.query.text, state.category)
    val keys = results.map { "search:${it.id}" }
    // Kanaldan dönülmüşse odak sonuç kartına, ilk gelişte arama kutusuna gider.
    val returning = remember { cards.lastCard in keys }
    val focus = rememberCardFocus(keys, cards, restoreOnStart = returning)
    val field = remember { FocusRequester() }
    // Kutudan aşağı inince seçili filtreye gidilir.
    val selectedChip = remember { FocusRequester() }
    fun chip(id: String?) = if (state.category == id) Modifier.focusRequester(selectedChip) else Modifier
    LaunchedEffect(Unit) {
        if (returning) return@LaunchedEffect
        withFrameNanos { }
        runCatching { field.requestFocus() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(Screen.SEARCH.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 12.dp))
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField(
                state,
                field,
                onFocused = { cards.onFocused("") },
                onDown = { runCatching { selectedChip.requestFocus() } },
            )
            if (state.query.text.isNotEmpty()) {
                AppButton("Temizle", {
                    state.query = TextFieldValue()
                    field.requestFocus()
                })
            }
        }
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                // Filtredeyken sonuçlar değişse de odak filtrede kalır.
                .onFocusChanged { if (it.hasFocus) cards.onFocused("") }
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppButton("Tümü", { state.category = null }, chip(null), selected = state.category == null)
            Categories.all.forEach { item ->
                AppButton(item.title, { state.category = item.id }, chip(item.id), selected = state.category == item.id)
            }
        }
        if (results.isEmpty()) {
            Text(
                "Sonuç bulunamadı. Kanal adını kontrol edin veya kategori filtresini \"Tümü\" yapın.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            ChannelGrid(results, "search", cards, focus)
        }
    }
}

/** Kumanda odağı kutuda takılmaz: yön tuşları dışarı çıkar, OK ekran klavyesini açar. */
@Composable
private fun SearchField(
    state: SearchState,
    requester: FocusRequester,
    onFocused: () -> Unit,
    onDown: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = state.query,
        onValueChange = { state.query = it },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                keyboard?.hide()
                onDown()
            },
        ),
        modifier = Modifier
            .testTag(SEARCH_FIELD)
            .widthIn(min = 200.dp, max = 360.dp)
            .focusRequester(requester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                val selection: TextRange = state.query.selection
                val direction = when (event.key) {
                    Key.DirectionUp -> FocusDirection.Up
                    Key.DirectionDown -> {
                        if (event.type == KeyEventType.KeyDown) onDown()
                        return@onPreviewKeyEvent true
                    }
                    Key.DirectionLeft -> FocusDirection.Left.takeIf { selection.max == 0 }
                    Key.DirectionRight -> FocusDirection.Right.takeIf { selection.min == state.query.text.length }
                    Key.DirectionCenter -> {
                        if (event.type == KeyEventType.KeyUp) keyboard?.show()
                        return@onPreviewKeyEvent true
                    }
                    else -> null
                } ?: return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                true
            },
        decorationBox = { inner ->
            Box(
                Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape)
                    .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color.Gray, shape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (state.query.text.isEmpty()) {
                    Text("Kanal adı yazın", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                inner()
            }
        },
    )
}
