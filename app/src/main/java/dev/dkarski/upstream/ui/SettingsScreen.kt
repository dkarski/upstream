package dev.dkarski.upstream.ui

import androidx.annotation.DrawableRes
import com.mudita.mmd.components.switcher.SwitchMMD
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.radio_button.RadioButtonMMD
import androidx.compose.foundation.layout.width
import dev.dkarski.upstream.ui.components.SecondaryLayout
import dev.dkarski.upstream.R
import dev.dkarski.upstream.data.ControlMode
import dev.dkarski.upstream.ui.components.DottedDivider
import dev.dkarski.upstream.ui.theme.AppTheme

/** Rows of every list. MMD draws 65 to 80 dp; 64 dp shows one more row per E Ink page. */
val ListRowHeight = 64.dp

/**
 * Settings, reached from the game's top bar (the template's place for it). One list: how the game is played and the
 * shared settings first, then the rows that open information: How to play, About, and Tip jar last (the template's order).
 */
@Composable
fun SettingsScreen(
    vibration: Boolean,
    onVibrationChange: (Boolean) -> Unit,
    controlName: String,
    onControl: () -> Unit,
    languageName: String,
    onLanguage: () -> Unit,
    onHowToPlay: () -> Unit,
    onInspiration: () -> Unit,
    onTipJar: (() -> Unit)?,
    onAbout: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp)) {
            SettingsSwitchRow(stringResource(R.string.settings_vibration), checked = vibration, onCheckedChange = onVibrationChange)
            DottedDivider()
            SettingsRow(stringResource(R.string.settings_controls), onClick = onControl, value = controlName)
            DottedDivider()
            SettingsRow(stringResource(R.string.settings_language), onClick = onLanguage, value = languageName)
            DottedDivider()
            SettingsRow(stringResource(R.string.menu_how_to_play), onClick = onHowToPlay)
            DottedDivider()
            SettingsRow(stringResource(R.string.inspiration_entry), onClick = onInspiration)
            DottedDivider()
            SettingsRow(stringResource(R.string.about_title), onClick = onAbout)
            DottedDivider()
            if (onTipJar != null) {
                SettingsRow(stringResource(R.string.about_tip_jar), onClick = onTipJar)
                DottedDivider()
            }
        }
    }
}

@Composable
fun controlLabel(c: ControlMode) = stringResource(when (c) { ControlMode.DragAndTap -> R.string.control_both; ControlMode.Drag -> R.string.control_drag; ControlMode.Tap -> R.string.control_tap })

/** Controls: one setting with a choice of three, on its own screen like Language (radio rows, the choice returns to Settings). */
@Composable
fun ControlScreen(selected: ControlMode, onSelect: (ControlMode) -> Unit, onBack: () -> Unit) {
    SecondaryLayout(stringResource(R.string.settings_controls), onBack) {
        Column(Modifier.fillMaxSize()) {
            ControlMode.entries.forEach { c ->
                val hint = stringResource(when (c) { ControlMode.DragAndTap -> R.string.control_both_hint; ControlMode.Drag -> R.string.control_drag_hint; ControlMode.Tap -> R.string.control_tap_hint })
                Column(Modifier.fillMaxWidth().clickable(onClick = { onSelect(c) }, role = Role.RadioButton, interactionSource = null, indication = null)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = ListRowHeight).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButtonMMD(selected = selected == c, onClick = null)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            TextMMD(controlLabel(c), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                            TextMMD(hint, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    DottedDivider(Modifier.padding(start = 56.dp))
                }
            }
        }
    }
}

/** A row with a switch; the whole row toggles it. */
@Composable
fun SettingsSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch,
                interactionSource = null,
                indication = null,
            )
            .clearAndSetSemantics { contentDescription = label } // one node: the label with the switch state
            .heightIn(min = ListRowHeight).padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextMMD(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        // The row handles the toggle (bigger touch area, one semantics node).
        SwitchMMD(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun SettingsRow(
    label: String,
    onClick: () -> Unit,
    @DrawableRes chevron: Int = R.drawable.ic_chevron_right,
    value: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button, interactionSource = null, indication = null)
            .heightIn(min = ListRowHeight).padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextMMD(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (value != null) {
            // The current value on the right, like the template and the system Settings; values are kept short.
            TextMMD(
                value,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp, end = 4.dp).widthIn(max = 170.dp),
            )
        }
        Icon(painterResource(chevron), contentDescription = null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Preview(widthDp = 360, heightDp = 600, showBackground = true)
@Composable
private fun SettingsPreview() {
    AppTheme { SettingsScreen(true, {}, "Drag or tap", {}, "English", {}, {}, {}, null, {}) }
}
