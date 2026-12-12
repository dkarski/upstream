package dev.dkarski.upstream.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import dev.dkarski.upstream.R
import dev.dkarski.upstream.game.Species
import dev.dkarski.upstream.ui.components.DottedDivider
import dev.dkarski.upstream.ui.components.SecondaryLayout

/**
 * The catalog of puzzles: one place per page, paged with arrows (circular), the place's puzzles below.
 * It opens on the place of the open puzzle. Paging never changes the open puzzle; only choosing a number does.
 * Markers: a plain number = nothing kept; a dot = a started attempt that can be resumed;
 * an underlined number = solved before; both = solved before and started again; a frame = the puzzle that is open now.
 */
@Composable
fun CatalogScreen(game: GameController, atlas: IllustrationAtlas, species: Map<String, Species>, onBack: () -> Unit, onChoose: (Int) -> Unit) {
    val catalog = game.catalog
    var place by rememberSaveable { mutableIntStateOf(game.placeIndex) }
    val current = catalog.places[place]
    val tile: @Composable (Int, Modifier, Dp) -> Unit = { id, modifier, height ->
        PuzzleTile(catalog.numberOf(id), id == game.currentId, game.wasSolved(id), game.hasAttempt(id), modifier, height) { onChoose(id) }
    }
    val ink = MaterialTheme.colorScheme.onSurface
    val prev = { place = catalog.placeBefore(place) }
    val next = { place = catalog.placeAfter(place) }
    val sp = species.getValue(current.key)
    // Chapter page (the owner's choice, iterations 2 and 3): a close X, one picture, the name on one line, four numbers
    // per row with dotted separators, one pair of arrows at the bottom. The open puzzle's mark: four corners on a square.
    SecondaryLayout(stringResource(R.string.menu_puzzles), onBack, close = true) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            Sprite(atlas, sp.fish3)
            Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                TextMMD(placeName(current.key), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DottedDivider()
            current.levelIds.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().zIndex(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { id -> tile(id, Modifier.weight(1f), 54.dp) }
                }
                DottedDivider()
            }
            Spacer(Modifier.weight(1f))
            val pageLabel = stringResource(R.string.catalog_place_position, place + 1, catalog.places.size)
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                PageArrow(mirrored = true, stringResource(R.string.catalog_previous_place), prev)
                TextMMD("${place + 1} / ${catalog.places.size}", Modifier.weight(1f).semantics { contentDescription = pageLabel }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                PageArrow(mirrored = false, stringResource(R.string.catalog_next_place), next)
            }
        }
    }
}

/** One of the game's own pictures, at the pixels it was drawn in (nearest neighbour, no blur). */
@Composable
private fun Sprite(atlas: IllustrationAtlas, name: String) {
    val bitmap = atlas.image(name, false)
    val d = LocalDensity.current
    Image(
        bitmap.asImageBitmap(), null,
        Modifier.size(with(d) { bitmap.width.toDp() }, with(d) { bitmap.height.toDp() }),
        filterQuality = FilterQuality.None,
    )
}

@Composable
private fun PuzzleTile(number: Int, isCurrent: Boolean, solved: Boolean, attempt: Boolean, modifier: Modifier, height: Dp = 64.dp, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val state = buildList {
        if (isCurrent) add(stringResource(R.string.catalog_state_open))
        if (attempt) add(stringResource(R.string.catalog_state_started))
        if (solved) add(stringResource(R.string.catalog_state_solved))
    }.joinToString(", ")
    val label = stringResource(R.string.catalog_puzzle_description, number) + if (state.isEmpty()) "" else ", $state"
    Column(
        modifier
            .height(height)
            .then(if (isCurrent) Modifier.drawBehind { drawOpenMark(ink) } else Modifier)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, interactionSource = null, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TextMMD(
            number.toString(),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            textDecoration = if (solved) TextDecoration.Underline else TextDecoration.None,
        )
        // The dot slot always takes its space, so numbers do not shift between tiles.
        Box(Modifier.padding(top = 4.dp).size(8.dp).then(if (attempt) Modifier.background(ink, CircleShape) else Modifier))
    }
}

@Composable
internal fun PageArrow(mirrored: Boolean, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(64.dp).clickable(role = Role.Button, onClickLabel = description, interactionSource = null, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_chevron_right), contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(36.dp).graphicsLayer { scaleX = if (mirrored) -1f else 1f },
        )
    }
}

/** The mark of the puzzle that is open now: the four corners of the board's selection mark on a small square, clear of the separators. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOpenMark(ink: androidx.compose.ui.graphics.Color) {
    val side = 42.dp.toPx(); val arm = 10.dp.toPx()
    val left = (size.width - side) / 2; val top = (size.height - side) / 2
    val round = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    for ((cx, sx) in listOf(left to 1f, left + side to -1f)) for ((cy, sy) in listOf(top to 1f, top + side to -1f)) {
        drawPath(Path().apply { moveTo(cx, cy + sy * arm); lineTo(cx, cy); lineTo(cx + sx * arm, cy) }, ink, style = round)
    }
}
