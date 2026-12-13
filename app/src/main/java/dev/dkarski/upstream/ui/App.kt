package dev.dkarski.upstream.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.mudita.mmd.components.text.TextMMD
import dev.dkarski.upstream.AppConfig
import dev.dkarski.upstream.R
import dev.dkarski.upstream.data.AppLanguages
import dev.dkarski.upstream.data.ControlMode
import dev.dkarski.upstream.game.Species
import dev.dkarski.upstream.ui.components.HeaderOutlinedButton
import dev.dkarski.upstream.ui.components.SecondaryLayout
import dev.dkarski.upstream.ui.game.CatalogScreen
import dev.dkarski.upstream.ui.game.GameController
import dev.dkarski.upstream.ui.game.GameScreen
import dev.dkarski.upstream.ui.game.IllustrationAtlas

enum class Screen { Game, Catalog, HowToPlay, Inspiration, Settings, Control, Language, About, AboutPrivacy, AboutTerms, AboutLicenses, TipJar }

/** Where Back goes from each screen; null = leave the app. Add domain screens here. */
internal fun Screen.parent(): Screen? = when (this) {
    Screen.Game -> null
    Screen.Catalog, Screen.Settings -> Screen.Game
    Screen.HowToPlay, Screen.Inspiration, Screen.Control, Screen.Language, Screen.About -> Screen.Settings
    Screen.TipJar -> if (AppConfig.TIP_JAR_IN_ABOUT) Screen.About else Screen.Settings
    Screen.AboutPrivacy, Screen.AboutTerms, Screen.AboutLicenses -> Screen.About
}

/**
 * Navigation and shared preferences. The game is the start screen (no start menu): the app opens on the last puzzle,
 * solved or not. The first launch shows the short instruction once, then the first puzzle.
 */
@Composable
fun App(
    game: GameController,
    atlas: IllustrationAtlas,
    species: Map<String, Species>,
    languageTag: String?,
    onLanguageChange: (String?) -> Unit,
    vibration: Boolean,
    onVibrationChange: (Boolean) -> Unit,
    control: ControlMode,
    onControlChange: (ControlMode) -> Unit,
    introSeen: Boolean,
    onIntroSeen: () -> Unit,
) {
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(if (introSeen) Screen.Game else Screen.HowToPlay) }
    // The instruction opened by the first launch returns to the game; from Settings it returns to Settings.
    var firstRunIntro by rememberSaveable { mutableStateOf(!introSeen) }
    val screenStates = rememberSaveableStateHolder()
    // Entering the catalog always starts on the place of the open puzzle: the page last browsed is not remembered.
    val openCatalog: () -> Unit = { screenStates.removeState(Screen.Catalog.name); screen = Screen.Catalog }
    val back: () -> Unit = {
        if (screen == Screen.HowToPlay && firstRunIntro) { firstRunIntro = false; onIntroSeen(); screen = Screen.Game }
        else screen.parent()?.let { screen = it }
    }
    // Back from any screen except the game returns one level; from the game it leaves the app. Nothing is lost either way:
    // every move is already stored.
    BackHandler(enabled = screen.parent() != null, onBack = back)
    val about = remember(context) {
        AboutInfo(
            context.getString(R.string.app_name),
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty(),
            AppConfig.DEVELOPER_NAME,
        )
    }
    var emailAvailable by remember { mutableStateOf(hasEmailApp(context)) }
    var contactCopied by rememberSaveable { mutableStateOf(false) }
    val contact = if (AppConfig.DEVELOPER_EMAIL.isBlank()) null else ContactState(AppConfig.DEVELOPER_EMAIL, emailAvailable, contactCopied)
    val supportEnabled = isSupportUrl(AppConfig.SUPPORT_URL)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        screenStates.SaveableStateProvider(screen.name) {
            when (screen) {
                Screen.Game -> GameScreen(game, atlas, species, control, vibration, onCatalog = openCatalog, onSettings = { screen = Screen.Settings })
                Screen.Catalog -> CatalogScreen(game, atlas, species, onBack = back, onChoose = { id -> game.open(id); screen = Screen.Game })
                Screen.HowToPlay -> SecondaryLayout(
                    stringResource(R.string.menu_how_to_play), back,
                    showBack = !firstRunIntro,
                    // Beside Skip a long translated title takes a second line instead of being cut.
                    titleContent = { TextMMD(stringResource(R.string.menu_how_to_play), fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    // First launch: Skip in the bar. Later: the ordinary back arrow of a Settings row.
                    actions = { if (firstRunIntro) HeaderOutlinedButton(stringResource(R.string.tutorial_skip), back) },
                ) { padding ->
                    TutorialScreen(atlas, species.getValue(game.catalog.places[0].key), game.catalog.places[0].key, firstPuzzle = game.levels[game.catalog.first].start, onDone = { if (firstRunIntro) back() else screen = Screen.Game }, firstRun = firstRunIntro, contentPadding = padding)
                }
                Screen.Settings -> SecondaryLayout(stringResource(R.string.settings_title), back) { padding ->
                    SettingsScreen(
                        vibration = vibration,
                        onVibrationChange = onVibrationChange,
                        controlName = controlLabel(control),
                        onControl = { screen = Screen.Control },
                        languageName = AppLanguages.find(languageTag)?.nativeName ?: stringResource(R.string.language_system_default),
                        onLanguage = { screenStates.removeState(Screen.Language.name); screen = Screen.Language }, // a fresh list, not the last search
                        onHowToPlay = { screen = Screen.HowToPlay },
                        onInspiration = { screen = Screen.Inspiration },
                        onTipJar = if (supportEnabled && !AppConfig.TIP_JAR_IN_ABOUT) { { screen = Screen.TipJar } } else null,
                        onAbout = { contactCopied = false; screen = Screen.About },
                        contentPadding = padding,
                    )
                }
                Screen.Inspiration -> InspirationScreen(
                    onBack = back,
                    onContact = {
                        if (!openContactEmail(context, AppConfig.CONTACT_SUBJECT)) {
                            // Reuse About's address and copy action when there is no mail app.
                            contactCopied = false
                            screen = Screen.About
                        }
                    },
                )
                Screen.Control -> ControlScreen(control, onSelect = { onControlChange(it); screen = Screen.Settings }, onBack = back)
                Screen.Language -> LanguageScreen(languageTag, onSelect = { tag ->
                    screen = Screen.Settings
                    onLanguageChange(tag)
                }, onBack = back)
                Screen.About -> SecondaryLayout(stringResource(R.string.about_title), back) { padding ->
                    AboutScreen(
                        about = about,
                        contact = contact,
                        onContact = { if (!openContactEmail(context, AppConfig.CONTACT_SUBJECT)) emailAvailable = false },
                        onCopyEmail = { copyDeveloperEmail(context); contactCopied = true },
                        onPage = { screen = when (it) { AboutPage.Privacy -> Screen.AboutPrivacy; AboutPage.Terms -> Screen.AboutTerms; AboutPage.Licenses -> Screen.AboutLicenses } },
                        onTipJar = if (supportEnabled && AppConfig.TIP_JAR_IN_ABOUT) { { screen = Screen.TipJar } } else null,
                        contentPadding = padding,
                    )
                }
                Screen.AboutPrivacy, Screen.AboutTerms, Screen.AboutLicenses -> {
                    val page = when (screen) { Screen.AboutPrivacy -> AboutPage.Privacy; Screen.AboutTerms -> AboutPage.Terms; else -> AboutPage.Licenses }
                    AboutPageScreen(page, about, contact, onBack = back)
                }
                Screen.TipJar -> SecondaryLayout(stringResource(R.string.about_tip_jar), back) { padding ->
                    TipJarScreen(AppConfig.SUPPORT_URL, padding)
                }
            }
        }
    }
}
