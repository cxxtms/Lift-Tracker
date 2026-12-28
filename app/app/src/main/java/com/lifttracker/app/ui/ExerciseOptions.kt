package com.lifttracker.app.ui

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * An exercise card that is swiped left or right to switch between the exercises of its place in the
 * routine; past the last one comes the first. [content] gets a function that does the same as a
 * swipe: 1 for the next option, -1 for the one before. With [enabled] false or one option it stays put.
 */
@Composable
internal fun SwipeBetweenOptions(
    count: Int,
    shown: Int,
    enabled: Boolean,
    onShow: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (step: (Int) -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val flingSpeed = with(LocalDensity.current) { 500.dp.toPx() }
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(1) }
    var settling by remember { mutableStateOf<Job?>(null) }
    // The switch the running slide-out is about to make; 0 when there is none.
    var pendingStep by remember { mutableIntStateOf(0) }
    val canSwitch by rememberUpdatedState(enabled && count > 1)
    val currentCount by rememberUpdatedState(count)
    val currentShown by rememberUpdatedState(shown)
    val currentOnShow by rememberUpdatedState(onShow)

    // Slides the card out, switches, and slides the other exercise in behind it; 0 slides it back.
    fun settle(step: Int) {
        settling?.cancel()
        pendingStep = step
        settling = scope.launch {
            if (step != 0 && canSwitch) {
                animate(offset, -step.coerceIn(-1, 1) * width.toFloat(), animationSpec = tween(130, easing = FastOutLinearInEasing)) { value, _ -> offset = value }
                // A set may have been ticked on the watch meanwhile.
                if (canSwitch) {
                    currentOnShow((currentShown + step).mod(currentCount))
                    offset = step.coerceIn(-1, 1) * width.toFloat()
                }
            }
            pendingStep = 0
            animate(offset, 0f, animationSpec = tween(180, easing = LinearOutSlowInEasing)) { value, _ -> offset = value }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .draggable(
                state = rememberDraggableState { delta -> offset += delta },
                orientation = Orientation.Horizontal,
                enabled = enabled && count > 1,
                onDragStarted = {
                    settling?.cancel()
                    pendingStep = 0
                    focusManager.clearFocus()
                },
                onDragStopped = { velocity ->
                    val flung = abs(velocity) > flingSpeed && velocity * offset > 0f
                    settle(
                        when {
                            !flung && abs(offset) < width * 0.3f -> 0
                            offset < 0f -> 1
                            else -> -1
                        }
                    )
                }
            )
            .graphicsLayer {
                translationX = offset
                alpha = 1f - 0.6f * (abs(offset) / width).coerceAtMost(1f)
            }
    ) {
        content { step ->
            focusManager.clearFocus()
            offset = 0f
            // A tap during the slide counts on top of the one before.
            settle(pendingStep + step)
        }
    }
}

/** "‹ Option 1 of 2 · swipe to switch ›" on an exercise card; [locked] once a set is done. */
@Composable
internal fun ExerciseOptionBar(count: Int, shown: Int, locked: Boolean, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OptionArrow("‹", str(R.string.exercise_option_previous), "exercise_option_previous", !locked) { onStep(-1) }
        Text(
            text = str(if (locked) R.string.exercise_option_locked else R.string.exercise_option_swipe, shown + 1, count),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .testTag("exercise_option_label")
        )
        OptionArrow("›", str(R.string.exercise_option_next), "exercise_option_next", !locked) { onStep(1) }
    }
}

@Composable
private fun OptionArrow(sign: String, description: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 40.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        val color = MaterialTheme.colorScheme.secondary
        Text(sign, color = if (enabled) color else color.copy(alpha = 0.3f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
