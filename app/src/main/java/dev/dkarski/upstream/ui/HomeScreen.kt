package dev.dkarski.upstream.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import dev.dkarski.upstream.R
import dev.dkarski.upstream.ui.components.HeaderIcon
import dev.dkarski.upstream.ui.theme.AppTheme

/** Replace the empty content with your app's domain UI. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onSettings: () -> Unit, content: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize()) {
        TopAppBarMMD(
            // Temporary: MMD 1.0.2 passes its 3 dp divider to width(), so it draws 1 px; native Mudita
            // apps show 3 dp. Every top bar does the same; remove it when MMD draws the line correctly.
            showDivider = false,
            // One line: a long app name is cut instead of growing the top bar.
            title = { TextMMD(stringResource(R.string.app_name), fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            actions = {
                IconButton(onClick = onSettings) {
                    Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title), Modifier.size(HeaderIcon))
                }
            },
        )
        HorizontalDividerMMD()
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

@Preview(widthDp = 360, heightDp = 600, showBackground = true)
@Composable
private fun HomePreview() { AppTheme { HomeScreen({}) } }
