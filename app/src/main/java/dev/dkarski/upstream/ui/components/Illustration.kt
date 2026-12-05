package dev.dkarski.upstream.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource

/**
 * A line illustration drawn in the ink colour, so it follows the colour scheme. Decoration only, so no description
 * unless the picture itself carries information.
 */
@Composable
fun Illustration(@DrawableRes drawable: Int, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Image(painterResource(drawable), contentDescription, modifier, colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground))
}
