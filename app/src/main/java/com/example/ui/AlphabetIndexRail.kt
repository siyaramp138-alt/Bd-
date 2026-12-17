package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

val ALPHABET_INDEX_LETTERS: List<Char> = ('A'..'Z').toList() + '#'

/**
 * Returns the A–Z bucket for a display name, or '#' for digits/symbols/blank strings.
 */
fun alphabetBucketFor(name: String): Char {
    val first = name.trim().firstOrNull()?.uppercaseChar() ?: return '#'
    return if (first in 'A'..'Z') first else '#'
}

/**
 * Finds the best LazyColumn scroll index for a selected A–Z letter.
 * Matches the first item starting with [letter], or falls back to the closest subsequent letter
 * (or last item) so dragging continuously scrubs through the list smoothly.
 */
fun <T> findAlphabetScrollIndex(
    items: List<T>,
    letter: Char,
    headerOffset: Int,
    nameSelector: (T) -> String
): Int? {
    if (items.isEmpty()) return null
    val exactIndex = items.indexOfFirst { alphabetBucketFor(nameSelector(it)) == letter }
    if (exactIndex >= 0) return headerOffset + exactIndex

    val targetRank = ALPHABET_INDEX_LETTERS.indexOf(letter).takeIf { it >= 0 } ?: 0
    val nextIndex = items.indexOfFirst { item ->
        val bucket = alphabetBucketFor(nameSelector(item))
        val rank = ALPHABET_INDEX_LETTERS.indexOf(bucket)
        rank >= targetRank
    }
    return if (nextIndex >= 0) headerOffset + nextIndex else headerOffset + items.lastIndex
}

/**
 * Sleek right-side A–Z alphabetical quick-scroll rail with touch & vertical drag scrubbing
 * plus a floating letter indicator bubble.
 */
@Composable
fun AlphabetIndexRail(
    availableLetters: Set<Char>,
    onSelectLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "alphabet_rail"
) {
    val latestOnSelect by rememberUpdatedState(onSelectLetter)
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var railHeightPx by remember { mutableIntStateOf(1) }

    fun letterForY(y: Float): Char {
        val fraction = (y / railHeightPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 0.9999f)
        val idx = (fraction * ALPHABET_INDEX_LETTERS.size).toInt()
            .coerceIn(0, ALPHABET_INDEX_LETTERS.lastIndex)
        return ALPHABET_INDEX_LETTERS[idx]
    }

    Row(
        modifier = modifier.padding(end = 3.dp, top = 12.dp, bottom = 76.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Floating active-letter preview bubble while scrubbing/tapping
        AnimatedVisibility(
            visible = activeLetter != null,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(54.dp)
                    .testTag("${testTagPrefix}_bubble")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeLetter?.toString().orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Right-edge A-Z Pill Rail
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .semantics { contentDescription = "A to Z alphabetical index" }
                .testTag(testTagPrefix)
                .onSizeChanged { size -> railHeightPx = size.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { offset ->
                            val picked = letterForY(offset.y)
                            activeLetter = picked
                            latestOnSelect(picked)
                            tryAwaitRelease()
                            activeLetter = null
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            val picked = letterForY(offset.y)
                            activeLetter = picked
                            latestOnSelect(picked)
                        },
                        onVerticalDrag = { change, _ ->
                            val picked = letterForY(change.position.y)
                            if (activeLetter != picked) {
                                activeLetter = picked
                                latestOnSelect(picked)
                            }
                        },
                        onDragEnd = { activeLetter = null },
                        onDragCancel = { activeLetter = null }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                ALPHABET_INDEX_LETTERS.forEach { letter ->
                    val isAvailable = letter in availableLetters
                    val isSelected = activeLetter == letter
                    Text(
                        text = letter.toString(),
                        fontSize = if (isSelected) 11.sp else 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = when {
                            isSelected -> FontWeight.ExtraBold
                            isAvailable -> FontWeight.Bold
                            else -> FontWeight.Normal
                        },
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            isAvailable -> MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_${letter.lowercaseChar().toString().lowercase(Locale.ROOT)}")
                    )
                }
            }
        }
    }
}
