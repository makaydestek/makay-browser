package com.makay.browser.ui.tv

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.makay.browser.ui.theme.MakayPrimary

/**
 * Kumanda (D-pad) için net odak halkası.
 * Zaten focusable bileşenlerin (IconButton, clickable) üstüne ekleyin.
 * TV dışı cihazlarda no-op.
 */
fun Modifier.tvFocusRing(
    enabled: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.04f
): Modifier = composed {
    if (!enabled) return@composed this
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .scale(if (focused) focusedScale else 1f)
        .border(
            width = if (focused) 2.dp else 0.dp,
            color = if (focused) MakayPrimary else Color.Transparent,
            shape = shape
        )
}
