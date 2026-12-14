package dev.dkarski.upstream.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import dev.dkarski.upstream.R
import dev.dkarski.upstream.data.ControlMode
import dev.dkarski.upstream.game.Board
import dev.dkarski.upstream.game.Species
import dev.dkarski.upstream.ui.components.AppButton
import dev.dkarski.upstream.ui.components.AppOutlinedButton
import dev.dkarski.upstream.ui.game.BoardOverlay
import dev.dkarski.upstream.ui.game.BoardView
import dev.dkarski.upstream.ui.game.FrameStyle
import dev.dkarski.upstream.ui.game.IllustrationAtlas
import dev.dkarski.upstream.ui.game.Margins
import dev.dkarski.upstream.ui.game.PlaceTitle
import dev.dkarski.upstream.ui.game.UpstreamPainter
import dev.dkarski.upstream.ui.game.placeName

const val TUTORIAL_STEPS = 7

/** The tutorial's own puzzle, independent of the 120 levels: one plant stands in the fish's way and has to step aside once. */
internal val TutorialStart: Board = Board.parse("oooooo" + "ooobo" + "o" + "AAobo" + "o" + "oooooo".repeat(3))

/**
 * How to play: the story of solving one very simple puzzle, step by step on a real board with the game's own
 * illustrations: the aim, the directions pieces move in, selecting, choosing a free place, the way open, swimming out,
 * and last the game screen's own header, with an arrow to the way to all the puzzles.
 * Not interactive. First launch shows it with Skip in the top bar; later it is the Settings row "How to play".
 */
@Composable
fun TutorialScreen(atlas: IllustrationAtlas, species: Species, placeKey: String, firstPuzzle: Board, onDone: () -> Unit, firstRun: Boolean = false, contentPadding: PaddingValues = PaddingValues()) {
    // Plain remember on purpose: every opening starts at step 1, nothing is kept from an earlier visit.
    var step by remember { mutableIntStateOf(0) }
    val start = TutorialStart
    val hero = start.targetIndex
    val plant = start.pieces.indexOfFirst { it.id == 'b' }
    val opened = remember { start.move(plant, -1) }
    val finished = remember { opened.move(hero, 4) }
    val board = if (step < 3) start else if (step < 5) opened else finished // the header step draws its own
    val overlay = when (step) {
        1 -> BoardOverlay(hintPieces = setOf(hero, plant))
        2 -> BoardOverlay(selected = plant, showReachable = true)
        4 -> BoardOverlay(selected = hero, showReachable = true)
        else -> BoardOverlay()
    }
    val painter = remember(atlas, species) {
        UpstreamPainter(atlas, species, FrameStyle.Plain, Margins(.3f, .2f, .54f, .2f))
    }
    val texts = listOf(R.string.tutorial_1, R.string.tutorial_2, R.string.tutorial_3, R.string.tutorial_4, R.string.tutorial_5, R.string.tutorial_6, R.string.tutorial_7)

    Box(Modifier.fillMaxSize().padding(contentPadding)) {
        if (step == TUTORIAL_STEPS - 1) {
            val gamePainter = remember(atlas, species) { UpstreamPainter(atlas, species, FrameStyle.Plain) }
            HeaderStep(firstPuzzle, gamePainter, placeName(placeKey))
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (step < TUTORIAL_STEPS - 1) {
                    BoardView(
                        board = board, painter = painter, control = ControlMode.DragAndTap, selected = -1, onSelect = {}, onMove = { _, _ -> },
                        description = stringResource(R.string.game_board_description), modifier = Modifier.fillMaxSize(),
                        interactive = false, overlayExtra = overlay,
                    )
                }
            }
            // As tall as the longest step in this language, so that the board does not change size between steps.
            val style = MaterialTheme.typography.bodyLarge
            val textWidth = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 40.dp).roundToPx() }
            val textHeight = rememberTextHeight(style, textWidth)
            val all = texts.map { stringResource(it) }
            val boxHeight = with(LocalDensity.current) { maxOf(88.dp, all.maxOf(textHeight).toDp()) }
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 20.dp)) {
                TextMMD(stringResource(R.string.tutorial_step, step + 1, TUTORIAL_STEPS), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(boxHeight)) {
                    TextMMD(all[step], style = style)
                }
            }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppOutlinedButton(stringResource(R.string.tutorial_back), onClick = { step-- }, modifier = Modifier.weight(1f), enabled = step > 0)
                if (step < TUTORIAL_STEPS - 1) AppButton(stringResource(R.string.tutorial_next), onClick = { step++ }, modifier = Modifier.weight(1f))
                else AppButton(stringResource(if (firstRun) R.string.tutorial_done else R.string.tutorial_return), onClick = onDone, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** The ordinary game header, with a curved pointer to its catalog icon. */
@Composable
private fun HeaderStep(board: Board, painter: UpstreamPainter, place: String) {
    var iconCenter by remember { mutableStateOf(Offset.Unspecified) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().clipToBounds().onGloballyPositioned { origin = it.boundsInRoot().topLeft }) {
        Column(Modifier.fillMaxSize()) {
            // Same constraints, alignment, margins and action height as the game below its top bar.
            // The instruction panel is drawn over this full-size layout, never used to shrink it.
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Bottom) {
                PlaceTitle(
                    place, number = 1, solved = null, description = place,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    onCatalog = {},
                    catalogIconModifier = Modifier.onGloballyPositioned { iconCenter = it.boundsInRoot().center },
                )
                BoardView(
                    board = board, painter = painter, control = ControlMode.Tap, selected = -1, onSelect = {}, onMove = { _, _ -> },
                    description = stringResource(R.string.game_board_description),
                    modifier = Modifier.fillMaxWidth(), interactive = false, exitTarget = true,
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppOutlinedButton(stringResource(R.string.game_undo), {}, Modifier.weight(1f), enabled = false)
                AppOutlinedButton(stringResource(R.string.game_restart), {}, Modifier.weight(1f), enabled = false)
            }
        }
        Canvas(Modifier.matchParentSize()) {
            if (iconCenter.isSpecified) {
                val tip = iconCenter - origin + Offset(0f, 20.dp.toPx())
                val shaft = Path().apply {
                    moveTo(tip.x + 12.dp.toPx(), tip.y + 82.dp.toPx())
                    quadraticBezierTo(tip.x + 25.dp.toPx(), tip.y + 41.dp.toPx(), tip.x, tip.y)
                }
                val head = Path().apply {
                    moveTo(tip.x - 3.dp.toPx(), tip.y + 20.dp.toPx())
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x + 20.dp.toPx(), tip.y + 8.dp.toPx())
                }
                // A paper-colored halo keeps the pointer separate from the board's frame and dots.
                for (path in listOf(shaft, head)) {
                    drawPath(path, paper, style = Stroke(11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                for (path in listOf(shaft, head)) {
                    drawPath(path, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}
