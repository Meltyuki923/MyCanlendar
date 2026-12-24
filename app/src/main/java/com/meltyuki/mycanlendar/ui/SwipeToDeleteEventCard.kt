package com.meltyuki.mycanlendar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.Occurrence
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * A card that reveals a Delete action when dragged to the left. Releasing past
 * roughly one third of the action width snaps it open; a normal tap on the
 * shifted card closes it instead of opening the editor.
 */
@Composable
fun SwipeToDeleteEventCard(
    occurrence: Occurrence,
    zone: ZoneId,
    onClick: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val offset = remember(occurrence.event.id, occurrence.occurrenceDate) { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val revealPx = with(LocalDensity.current) { 96.dp.toPx() }

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.matchParentSize(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        coroutineScope.launch { offset.animateTo(0f) }
                        onDeleteRequest()
                    },
                    modifier = Modifier.width(96.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(stringResource(R.string.delete))
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .pointerInput(occurrence.event.id, occurrence.occurrenceDate, revealPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            coroutineScope.launch {
                                offset.snapTo((offset.value + dragAmount).coerceIn(-revealPx, 0f))
                            }
                        },
                        onDragEnd = {
                            coroutineScope.launch {
                                val target = if (offset.value <= -revealPx * 0.35f) -revealPx else 0f
                                offset.animateTo(target)
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch { offset.animateTo(0f) }
                        },
                    )
                },
        ) {
            EventCard(
                occurrence = occurrence,
                zone = zone,
                onClick = {
                    if (offset.value < -0.5f) {
                        coroutineScope.launch { offset.animateTo(0f) }
                    } else {
                        onClick()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
