package dev.dkarski.upstream.ui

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import dev.dkarski.upstream.ui.game.UpstreamPainter

const val TUTORIAL_STEPS = 6

/** The tutorial's own puzzle, independent of the 120 levels: one plant stands in the fish's way and has to step aside once. */
internal val TutorialStart: Board = Board.parse("oooooo" + "ooobo" + "o" + "AAobo" + "o" + "oooooo".repeat(3))

/**
 * How to play: the story of solving one very simple puzzle, step by step on a real board with the game's own
 * illustrations: the aim, the directions pieces move in, selecting, choosing a free place, the way open, swimming out.
 * Not interactive. First launch shows it with Skip in the top bar; later it is the Settings row "How to play".
 */
@Composable
fun TutorialScreen(atlas: IllustrationAtlas, species: Species, onDone: () -> Unit, contentPadding: PaddingValues = PaddingValues()) {
    // Plain remember on purpose: every opening starts at step 1, nothing is kept from an earlier visit.
    var step by remember { mutableIntStateOf(0) }
    val start = TutorialStart
    val hero = start.targetIndex
    val plant = start.pieces.indexOfFirst { it.id == 'b' }
    val opened = remember { start.move(plant, -1) }
    val finished = remember { opened.move(hero, 4) }
    val board = if (step < 3) start else if (step < 5) opened else finished
    val overlay = when (step) {
        1 -> BoardOverlay(hintPieces = setOf(hero, plant))
        2 -> BoardOverlay(selected = plant, showReachable = true)
        4 -> BoardOverlay(selected = hero, showReachable = true)
        else -> BoardOverlay()
    }
    val painter = remember(atlas, species) {
        UpstreamPainter(atlas, species, FrameStyle.Plain, Margins(.3f, .2f, .54f, .2f))
    }
    val texts = listOf(R.string.tutorial_1, R.string.tutorial_2, R.string.tutorial_3, R.string.tutorial_4, R.string.tutorial_5, R.string.tutorial_6)

    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            BoardView(
                board = board, painter = painter, control = ControlMode.DragAndTap, selected = -1, onSelect = {}, onMove = { _, _ -> },
                description = stringResource(R.string.game_board_description), modifier = Modifier.fillMaxSize(),
                interactive = false, overlayExtra = overlay,
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            TextMMD(stringResource(R.string.tutorial_step, step + 1, TUTORIAL_STEPS), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(88.dp)) {
                TextMMD(stringResource(texts[step]), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppOutlinedButton(stringResource(R.string.tutorial_back), onClick = { step-- }, modifier = Modifier.weight(1f), enabled = step > 0)
            if (step < TUTORIAL_STEPS - 1) AppButton(stringResource(R.string.tutorial_next), onClick = { step++ }, modifier = Modifier.weight(1f))
            else AppButton(stringResource(R.string.tutorial_done), onClick = onDone, modifier = Modifier.weight(1f))
        }
    }
}
