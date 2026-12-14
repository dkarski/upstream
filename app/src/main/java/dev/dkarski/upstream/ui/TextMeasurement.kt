package dev.dkarski.upstream.ui

import androidx.compose.runtime.Composable
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints

@Composable
internal fun rememberTextHeight(style: TextStyle, width: Int): (String) -> Int {
    val measurer = rememberTextMeasurer()
    val merged = LocalTextStyle.current.merge(style)
    return { text -> if (text.isEmpty()) 0 else measurer.measure(text, merged, constraints = Constraints(maxWidth = width)).size.height }
}
