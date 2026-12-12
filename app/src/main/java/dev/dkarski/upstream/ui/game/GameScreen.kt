package dev.dkarski.upstream.ui.game

import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import dev.dkarski.upstream.R
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextOverflow
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import dev.dkarski.upstream.ui.components.HeaderIcon
import dev.dkarski.upstream.ui.components.SecondaryLayout
import dev.dkarski.upstream.data.ControlMode
import dev.dkarski.upstream.game.Species
import dev.dkarski.upstream.ui.Haptic
import dev.dkarski.upstream.ui.components.AppButton
import dev.dkarski.upstream.ui.components.AppOutlinedButton
import dev.dkarski.upstream.ui.vibrate

/** Names of the places, in catalog order of [dev.dkarski.upstream.game.Catalog] keys. */
@Composable
fun placeName(key: String): String {
    val id = when (key) {
        "gdansk_bay" -> R.string.place_gdansk_bay
        "lower_vistula" -> R.string.place_lower_vistula
        "middle_vistula" -> R.string.place_middle_vistula
        "foothills" -> R.string.place_foothills
        "carpathian_streams" -> R.string.place_carpathian_streams
        else -> return key
    }
    return stringResource(id)
}

/**
 * The game: the board is the main element, full size. Top bar: "Upstream" and Settings. Directly above the board the
 * place and the puzzle number with the way to the catalog. Below it only Undo / Restart.
 * Nothing is reserved for messages: the solved moment and the restart question appear in a panel at the bottom that
 * may cover the lower part of the board, and the finished puzzle's panel can be closed. No move counter, score or progress.
 */
@Composable
fun GameScreen(game: GameController, atlas: IllustrationAtlas, species: Map<String, Species>, control: ControlMode, vibration: Boolean, onCatalog: () -> Unit, onSettings: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    var selected by rememberSaveable(game.currentId) { mutableIntStateOf(-1) }
    var confirmRestart by rememberSaveable(game.currentId) { mutableStateOf(false) }
    // Leaving the puzzle or changing its state closes the question; Back closes it first.
    if (!game.hasHistory) confirmRestart = false
    BackHandler(enabled = confirmRestart) { confirmRestart = false }
    val doRestart = { confirmRestart = false; selected = -1; game.restart() }

    val placeKey = game.catalog.places[game.placeIndex].key
    val painter = remember(atlas, placeKey) { UpstreamPainter(atlas, species.getValue(placeKey), FrameStyle.Plain) }
    val place = placeName(placeKey)
    val headerDescription = stringResource(R.string.game_header_description, place, game.number) + if (game.isSolved) " " + stringResource(R.string.game_solved) else ""
    val boardDescription = stringResource(R.string.game_board_description)

    val openCatalog = { selected = -1; confirmRestart = false; onCatalog() }
    val next = { selected = -1; game.next() }
    val undo = { selected = -1; game.undo() }
    val restart = { selected = -1; confirmRestart = true }
    val solvedLine = if (game.isSolved) stringResource(R.string.game_solved) else null
    val sheet = confirmRestart
    val spaced = Arrangement.spacedBy(12.dp)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GameHeader(onSettings = { selected = -1; onSettings() })
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Bottom) {
                PlaceTitle(place, game.number, solvedLine, headerDescription, Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp), openCatalog)
                BoardView(
                    board = game.board, painter = painter, control = control, selected = selected,
                    onSelect = { selected = it },
                    onMove = { piece, delta ->
                        if (delta != 0) {
                            game.move(piece, delta)
                            if (vibration) view.vibrate(Haptic.Tap)
                        }
                    },
                    description = boardDescription,
                    modifier = Modifier.fillMaxWidth(),
                    exitTarget = true,
                )
            }
            // Under the restart sheet the actions keep their place (invisible, out of the accessibility tree), so the board does not move.
            val actionsModifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                .then(if (sheet) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier)
            when {
                game.isSolved -> Row(actionsModifier, horizontalArrangement = spaced) {
                    // Solved: the next puzzle in black alone; after the last puzzle only Restart, outlined (nothing is pushed on).
                    if (game.isLast) AppOutlinedButton(stringResource(R.string.game_restart), onClick = restart, modifier = Modifier.weight(1f), enabled = !sheet)
                    else AppButton(stringResource(R.string.game_next), onClick = next, modifier = Modifier.weight(1f))
                }
                else -> UndoRestart(actionsModifier, spaced, game.hasHistory && !sheet, undo, restart)
            }
        }
        // The panel takes every touch inside it, so nothing under it (the board, the hidden actions) reacts to a missed tap on a button.
        if (sheet) BottomPanel(Modifier.align(Alignment.BottomCenter).pointerInput(Unit) { detectTapGestures { } }) {
            TextMMD(stringResource(R.string.game_restart_ask), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = spaced) {
                AppOutlinedButton(stringResource(R.string.game_restart_confirm), onClick = doRestart, modifier = Modifier.weight(1f))
                AppButton(stringResource(R.string.cancel), onClick = { confirmRestart = false }, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** A panel at the bottom of the screen that covers part of the board while it is there; no animation, no dimming. */
@Composable
private fun BottomPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    Column(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background, shape).border(2.dp, ink, shape)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp), // the sides and the bottom are the actions row's, so the buttons keep their size and place
        content = content,
    )
}

/**
 * The place and the puzzle number with the way to the catalog (the whole block is one target): the name, under it the
 * number, and "Solved" when the puzzle is finished. The text lines are centred on the screen and on each other; the
 * arrow is an extra beside the name, balanced by an empty space of its width on the other side, so it does not move the
 * name's visual centre.
 */
@Composable
internal fun PlaceTitle(place: String, number: Int, solved: String?, description: String, modifier: Modifier, onCatalog: () -> Unit, catalogIconModifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val arrow = 36.dp
    Column(
        modifier.clickable(role = Role.Button, interactionSource = null, indication = null, onClick = onCatalog).semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(arrow))
            TextMMD(place, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(painterResource(R.drawable.ic_chevron_down), null, catalogIconModifier.width(arrow).height(32.dp).padding(start = 4.dp), tint = ink)
        }
        val line = stringResource(R.string.game_number, number)
        TextMMD(if (solved == null) line else "$line · $solved", style = MaterialTheme.typography.bodyLarge, fontWeight = if (solved == null) null else FontWeight.Bold, maxLines = 1)
    }
}

/** Both actions are active exactly when there is a move history; inactive ones are drawn dotted (no grey). */
@Composable
private fun UndoRestart(modifier: Modifier, spaced: Arrangement.Horizontal, active: Boolean, undo: () -> Unit, restart: () -> Unit) {
    Row(modifier, horizontalArrangement = spaced) {
        AppOutlinedButton(stringResource(R.string.game_undo), onClick = undo, modifier = Modifier.weight(1f), enabled = active)
        AppOutlinedButton(stringResource(R.string.game_restart), onClick = restart, modifier = Modifier.weight(1f), enabled = active)
    }
}

/** The template's top bar (MMD, divider under it): the app's name and Settings, where the template puts it on its home screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameHeader(onSettings: () -> Unit) {
    TopAppBarMMD(
        showDivider = false, // temporary MMD 1.0.2 workaround, see SecondaryLayout
        title = { TextMMD(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, maxLines = 1) },
        actions = {
            IconButton(onClick = onSettings) {
                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title), Modifier.size(HeaderIcon))
            }
        },
    )
    HorizontalDividerMMD()
}
