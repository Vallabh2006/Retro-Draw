package com.retrodraw.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val SharpCorner = RoundedCornerShape(3.dp)
val CrispCorner = RoundedCornerShape(2.dp)

/**
 * Multi-stop cubic-eased gradient (non-linear) within the same hue.
 */
fun easedIndigoGradient(base: Color, accent: Color): Brush = Brush.verticalGradient(
    0.00f to accent.copy(alpha = 0.22f),
    0.25f to accent.copy(alpha = 0.14f),
    0.55f to accent.copy(alpha = 0.05f),
    0.85f to base.copy(alpha = 0.96f),
    1.00f to base
)

/**
 * Draws an extended highlight bar that sticks out 5dp past the text bounds.
 */
fun Modifier.extendedHighlight(color: Color, active: Boolean): Modifier = drawBehind {
    if (active) {
        val overhang = 5.dp.toPx()
        val barHeight = size.height * 0.36f
        drawRect(
            color = color.copy(alpha = 0.30f),
            topLeft = Offset(-overhang, size.height - barHeight),
            size = Size(size.width + overhang * 2f, barHeight)
        )
    }
}

/**
 * Preserves a visible keyboard/d-pad focus ring at all times.
 */
@Composable
fun Modifier.alwaysVisibleFocusRing(ringColor: Color = MaterialTheme.colorScheme.primary): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused }
        .focusable()
        .then(
            if (focused) Modifier.border(2.dp, ringColor, SharpCorner) else Modifier
        )
}

/**
 * Doherty-threshold (<200ms) mask reveal without bounce.
 */
@Composable
fun MaskReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.clipToBounds(),
        enter = expandVertically(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)),
        exit = shrinkVertically(
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing))
    ) {
        content()
    }
}

/**
 * Crisp non-pill rectangular segment button for one-line aligned controls.
 */
@Composable
fun SegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "SegmentBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "SegmentFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.98f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "SegmentScale"
    )
    Surface(
        shape = CrispCorner,
        color = bg,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = modifier
            .height(32.dp)
            .scale(scale)
            .alwaysVisibleFocusRing()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
