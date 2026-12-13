package dev.dkarski.upstream.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.ArrayRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.text.TextMMD
import dev.dkarski.upstream.R
import dev.dkarski.upstream.ui.components.AppButton
import dev.dkarski.upstream.ui.components.AppOutlinedButton
import dev.dkarski.upstream.ui.components.DottedDivider
import dev.dkarski.upstream.ui.components.Illustration
import dev.dkarski.upstream.ui.components.SecondaryLayout
import dev.dkarski.upstream.ui.game.PageArrow

/** One page of the note: a picture, a title, the story and, on some pages, a separate layer of facts. */
private class PictureLabel(@StringRes val text: Int, val x: Int, val y: Int, val atRightEdge: Boolean = false)

/** Positions in the pixels of the 440 x 232 journey picture. */
private val JourneyLabels = listOf(
    PictureLabel(R.string.inspiration_label_sea, 4, 76),
    PictureLabel(R.string.inspiration_label_river, 250, 164),
    // Held by the right edge, so a longer name grows inwards.
    PictureLabel(R.string.inspiration_label_mountains, 0, 118, atRightEdge = true),
)

private class InspirationPage(
    @DrawableRes val picture: Int,
    @StringRes val title: Int,
    @StringRes val text: Int,
    @ArrayRes val facts: Int? = null,
    @StringRes val pictureDescription: Int? = null,
    val pictureHeightPx: Int = PictureHeightPx,
    /** Names laid over the picture, so that it carries no lettering of its own. */
    val labels: List<PictureLabel> = emptyList(),
)

private val Pages = listOf(
    InspirationPage(R.drawable.inspiration_river, R.string.inspiration_river_title, R.string.inspiration_river_text),
    InspirationPage(R.drawable.inspiration_hero, R.string.inspiration_hero_title, R.string.inspiration_hero_text, R.array.inspiration_hero_facts),
    InspirationPage(R.drawable.inspiration_portrait, R.string.inspiration_certa_title, R.string.inspiration_certa_text, R.array.inspiration_certa_facts),
    InspirationPage(
        R.drawable.inspiration_route, R.string.inspiration_journey_title, R.string.inspiration_journey_text,
        R.array.inspiration_journey_facts, pictureDescription = R.string.inspiration_route_description, labels = JourneyLabels,
    ),
    InspirationPage(
        R.drawable.inspiration_europe, R.string.inspiration_poland_title, R.string.inspiration_poland_text,
        R.array.inspiration_poland_facts, pictureDescription = R.string.inspiration_europe_description,
        // The one larger picture: a reader from far away has to see where all this is.
        pictureHeightPx = 390,
    ),
    InspirationPage(
        R.drawable.inspiration_places, R.string.inspiration_places_title, R.string.inspiration_places_text,
        R.array.inspiration_places_facts, pictureDescription = R.string.inspiration_places_description,
    ),
    InspirationPage(R.drawable.inspiration_neighbours, R.string.inspiration_neighbours_title, R.string.inspiration_neighbours_text, R.array.inspiration_neighbours_facts),
    InspirationPage(
        R.drawable.inspiration_dam, R.string.inspiration_dam_title, R.string.inspiration_dam_text,
        R.array.inspiration_dam_facts,
    ),
    InspirationPage(
        R.drawable.inspiration_thanks, R.string.inspiration_thanks_title, R.string.inspiration_thanks_text,
        pictureHeightPx = 48,
    ),
    InspirationPage(
        R.drawable.inspiration_thanks, R.string.inspiration_author_title, R.string.inspiration_author_text,
        pictureHeightPx = 48,
    ),
)

/** The usual height of the picture area, in the pixels of the Kompakt, so that titles and text do not jump. */
private const val PictureHeightPx = 232

/**
 * "The Real River" (Settings): the author's short illustrated note on what is real behind the game. Fixed pages turned
 * with the catalog's arrows; the facts are a screen of their own, under its own title, so they never mix with the story.
 * Every opening starts at page 1. English and Polish are written to fit one screen each; where a translation is longer,
 * a page or its facts continue on further screens ("2 / 2" above the arrows), by the same rule for every language.
 * The note is laid out left to right: it exists in no right-to-left language and is shown in English there.
 */
@Composable
fun InspirationScreen(onBack: () -> Unit, onContact: () -> Unit) {
    // Plain remember on purpose, as in How to play: a new visit starts at page 1.
    var index by remember { mutableIntStateOf(0) }
    var part by remember { mutableIntStateOf(0) } // Int.MAX_VALUE: the last one, when a page is entered from behind
    var showFacts by remember { mutableStateOf(false) }
    var factsPart by remember { mutableIntStateOf(0) }
    val page = Pages[index]
    BackHandler(enabled = showFacts) { showFacts = false }
    val position = stringResource(R.string.inspiration_position, index + 1, Pages.size)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        SecondaryLayout(
            stringResource(if (showFacts) R.string.inspiration_facts else R.string.inspiration_entry),
            onBack = { if (showFacts) showFacts = false else onBack() },
            actions = {
                TextMMD(
                    "${index + 1} / ${Pages.size}",
                    Modifier.padding(end = 16.dp).semantics { contentDescription = position },
                    style = MaterialTheme.typography.titleMedium,
                )
            },
        ) {
            val facts = page.facts
            if (showFacts && facts != null) FactsPage(page, stringArrayResource(facts), factsPart, onPart = { factsPart = it }, onClose = { showFacts = false })
            else StoryPage(
                page, part,
                onPrevious = if (index > 0) { { index--; part = Int.MAX_VALUE } } else null,
                onNext = if (index < Pages.lastIndex) { { index++; part = 0 } } else null,
                onPart = { part = it },
                onFacts = { factsPart = 0; showFacts = true },
                onContact = onContact,
            )
        }
    }
}

/** Room for the "2 / 2" line of a page that continues. */
private val PartLineHeight = 20.dp

@Composable
private fun PartLine(part: Int, parts: Int) {
    if (parts > 1) Box(Modifier.fillMaxWidth().height(PartLineHeight), contentAlignment = Alignment.Center) {
        TextMMD("${part + 1} / $parts", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}

/** The height in pixels a text takes at this width, measured as it will be laid out. */
@Composable
internal fun rememberTextHeight(style: TextStyle, width: Int): (String) -> Int {
    val measurer = rememberTextMeasurer()
    val merged = LocalTextStyle.current.merge(style)
    return { text -> if (text.isEmpty()) 0 else measurer.measure(text, merged, constraints = Constraints(maxWidth = width)).size.height }
}

/** What the middle of the bottom row holds. */
private enum class Middle(@StringRes val label: Int?) {
    Empty(null), Facts(R.string.inspiration_facts), Contact(R.string.inspiration_author_contact), Back(R.string.inspiration_facts_back)
}

/**
 * The bottom row of both kinds of page. The arrows keep their places; a missing one leaves its space empty.
 * The middle is given as data: a composable passed in here kept a stale button, and swapping it crashed Compose.
 */
@Composable
private fun PageRow(onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, middle: Middle, onMiddle: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onPrevious != null) PageArrow(mirrored = true, stringResource(R.string.tutorial_back), onPrevious) else Spacer(Modifier.size(64.dp))
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            val label = middle.label
            if (label != null) {
                if (middle == Middle.Facts) AppOutlinedButton(stringResource(label), onMiddle, Modifier.fillMaxWidth())
                else AppButton(stringResource(label), onMiddle, Modifier.fillMaxWidth())
            }
        }
        if (onNext != null) PageArrow(mirrored = false, stringResource(R.string.tutorial_next), onNext) else Spacer(Modifier.size(64.dp))
    }
}

@Composable
private fun StoryPage(
    page: InspirationPage, part: Int, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, onPart: (Int) -> Unit,
    onFacts: () -> Unit, onContact: () -> Unit,
) {
    val density = LocalDensity.current
    val pictureHeight = with(density) { page.pictureHeightPx.toDp() }
    val title = stringResource(page.title)
    val text = stringResource(page.text)
    val thanks = page.title == R.string.inspiration_thanks_title
    val address = stringResource(R.string.inspiration_address)
    val credits = stringResource(R.string.inspiration_credits)
    // The sources are small print: it keeps this page in the same frame as the others.
    val creditsStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 15.sp)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth - with(density) { 32.dp.roundToPx() }
        val titleHeight = rememberTextHeight(MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black), width)
        val bodyHeight = rememberTextHeight(MaterialTheme.typography.bodyMedium, width)
        val boldHeight = rememberTextHeight(MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), width)
        val smallHeight = rememberTextHeight(creditsStyle, width)
        val available = constraints.maxHeight - with(density) { 64.dp.roundToPx() } // the arrows' row
        // The last unit of the thanks page, null, is its trailer: the address and the sources.
        val units: List<String?> = sentences(text) + if (thanks) listOf(null) else emptyList()
        fun screens(reserved: Int) = paginate(units) { screen, on ->
            with(density) {
                val head = titleHeight(title) + if (screen == 0) 10.dp.roundToPx() + page.pictureHeightPx + 4.dp.roundToPx() else 12.dp.roundToPx()
                val tail = if (null in on) 24.dp.roundToPx() + boldHeight(address) + smallHeight(credits) else 0
                head + bodyHeight(on.filterNotNull().joinToString("").trim()) + tail <= available - reserved
            }
        }
        var screens = screens(0)
        if (screens.size > 1) screens = screens(with(density) { PartLineHeight.roundToPx() })
        val shown = part.coerceIn(0, screens.lastIndex)
        val body = screens[shown].filterNotNull().joinToString("").trim()
        Column(Modifier.fillMaxSize()) {
            // Built anew for every screen: patching one screen into the next crashed Compose. It also starts at the top;
            // scrolling is only needed with a large system font.
            key(page, shown) { Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(4.dp))
                if (shown == 0) {
                    Box(Modifier.fillMaxWidth().height(pictureHeight), contentAlignment = Alignment.Center) {
                        Box {
                            Illustration(page.picture, contentDescription = page.pictureDescription?.let { stringResource(it) })
                            page.labels.forEach { label ->
                                // Absolute: the picture is not mirrored in right-to-left languages.
                                TextMMD(
                                    stringResource(label.text),
                                    Modifier.align(if (label.atRightEdge) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft).absoluteOffset(with(density) { label.x.toDp() }, with(density) { label.y.toDp() }),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                } else Spacer(Modifier.height(8.dp))
                TextMMD(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                if (body.isNotEmpty()) TextMMD(body, style = MaterialTheme.typography.bodyMedium)
                if (null in screens[shown]) {
                    Spacer(Modifier.height(16.dp))
                    TextMMD(address, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    TextMMD(credits, style = creditsStyle)
                }
            } }
            PartLine(shown, screens.size)
            val previous = if (shown > 0) { { onPart(shown - 1) } } else onPrevious
            val next = if (shown < screens.lastIndex) { { onPart(shown + 1) } } else onNext
            // The contact belongs to the very end; the facts are one tap away from every screen of their page.
            val middle = if (page.facts != null) Middle.Facts else if (next == null) Middle.Contact else Middle.Empty
            PageRow(previous, next, middle, onMiddle = if (page.facts != null) onFacts else onContact)
        }
    }
}

/**
 * The facts, apart from the story: each fact set off by a dotted line. The English and Polish texts are chosen to fit
 * one screen at the default font size; longer translations continue on the next one, a larger font also scrolls.
 */
@Composable
private fun FactsPage(page: InspirationPage, facts: Array<String>, part: Int, onPart: (Int) -> Unit, onClose: () -> Unit) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bodyHeight = rememberTextHeight(MaterialTheme.typography.bodyMedium, constraints.maxWidth - with(density) { 32.dp.roundToPx() })
        val available = constraints.maxHeight - with(density) { (64.dp + 16.dp).roundToPx() }
        val units = facts.flatMapIndexed { i, fact -> sentences(fact).map { i to it } }
        fun joined(on: List<Pair<Int, String>>) = on.groupBy({ it.first }, { it.second }).values.map { it.joinToString("").trim() }
        fun screens(reserved: Int) = paginate(units) { _, on ->
            val texts = joined(on)
            texts.sumOf { bodyHeight(it) } + (texts.size - 1) * with(density) { 13.dp.roundToPx() } <= available - reserved
        }
        var screens = screens(0)
        if (screens.size > 1) screens = screens(with(density) { PartLineHeight.roundToPx() })
        val shown = part.coerceIn(0, screens.lastIndex)
        Column(Modifier.fillMaxSize()) {
            key(page, shown) { Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                joined(screens[shown]).forEachIndexed { i, fact ->
                    if (i > 0) DottedDivider(Modifier.padding(vertical = 6.dp))
                    TextMMD(fact, style = MaterialTheme.typography.bodyMedium)
                }
            } }
            PartLine(shown, screens.size)
            PageRow(
                onPrevious = if (shown > 0) { { onPart(shown - 1) } } else null,
                onNext = if (shown < screens.lastIndex) { { onPart(shown + 1) } } else null,
                middle = Middle.Back, onMiddle = onClose,
            )
        }
    }
}
