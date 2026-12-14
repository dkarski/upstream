package dev.dkarski.upstream.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.buttons.ButtonMMD
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.text.TextMMD
import dev.dkarski.upstream.ui.theme.outlineBorder

val TileHeight = 56.dp
private val TilePadding = PaddingValues(horizontal = 4.dp)

/** A selectable tile: filled when selected, outlined otherwise (one choice among a few, e.g. the control mode). */
@Composable
fun ChoiceTile(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tile = modifier.height(TileHeight).semantics { this.selected = selected; role = Role.RadioButton; contentDescription = label }
    val content: @Composable () -> Unit = {
        TextMMD(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
    if (selected) ButtonMMD(onClick = onClick, modifier = tile, contentPadding = TilePadding) { content() }
    else OutlinedButtonMMD(onClick = onClick, modifier = tile, border = outlineBorder(), contentPadding = TilePadding) { content() }
}
