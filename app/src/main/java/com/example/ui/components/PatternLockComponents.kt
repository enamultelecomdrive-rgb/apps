package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.hypot

object PatternLockUtils {
    private const val PATTERN_PREFIX = "PATTERN:"

    fun isPatternLock(raw: String): Boolean =
        raw.trim().startsWith(PATTERN_PREFIX, ignoreCase = true)

    fun parsePatternDots(raw: String): List<Int> {
        if (!isPatternLock(raw)) return emptyList()
        val body = raw.trim().substringAfter(":").trim()
        if (body.isEmpty()) return emptyList()
        return body.split("-", ",", "→", " ")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..9 }
            .distinct()
    }

    fun encodePatternDots(dots: List<Int>): String {
        val clean = dots.filter { it in 1..9 }.distinct()
        return if (clean.isEmpty()) "" else "$PATTERN_PREFIX ${clean.joinToString("-")}"
    }

    fun formatPatternReadable(dots: List<Int>): String =
        dots.joinToString(" → ")
}

private fun dotCenter(indexOneBased: Int, width: Float, height: Float): Offset {
    val zero = indexOneBased - 1
    val col = zero % 3
    val row = zero / 3
    val padX = width * 0.2f
    val padY = height * 0.2f
    val stepX = (width - padX * 2f) / 2f
    val stepY = (height - padY * 2f) / 2f
    return Offset(padX + col * stepX, padY + row * stepY)
}

private fun hitTestDot(pos: Offset, width: Float, height: Float): Int? {
    val threshold = minOf(width, height) * 0.16f
    for (i in 1..9) {
        val center = dotCenter(i, width, height)
        if (hypot(pos.x - center.x, pos.y - center.y) <= threshold) {
            return i
        }
    }
    return null
}

private fun DrawScope.drawPatternGrid(
    dots: List<Int>,
    dragOffset: Offset?,
    lineColor: Color,
    activeDotColor: Color,
    startDotColor: Color,
    inactiveDotColor: Color,
    ringColor: Color,
    compact: Boolean,
) {
    val lineStroke = if (compact) 4.dp.toPx() else 6.dp.toPx()
    val outerR = if (compact) 7.dp.toPx() else 18.dp.toPx()
    val innerR = if (compact) 3.5.dp.toPx() else 7.dp.toPx()
    val inactiveR = if (compact) 3.dp.toPx() else 6.dp.toPx()

    // Connecting lines
    for (i in 0 until dots.size - 1) {
        val p1 = dotCenter(dots[i], size.width, size.height)
        val p2 = dotCenter(dots[i + 1], size.width, size.height)
        drawLine(
            color = lineColor,
            start = p1,
            end = p2,
            strokeWidth = lineStroke,
            cap = StrokeCap.Round,
        )
    }

    // Active finger drag line
    if (dragOffset != null && dots.isNotEmpty()) {
        val last = dotCenter(dots.last(), size.width, size.height)
        drawLine(
            color = lineColor.copy(alpha = 0.55f),
            start = last,
            end = dragOffset,
            strokeWidth = lineStroke * 0.8f,
            cap = StrokeCap.Round,
        )
    }

    // 9 dots
    for (i in 1..9) {
        val center = dotCenter(i, size.width, size.height)
        val orderIdx = dots.indexOf(i)
        if (orderIdx >= 0) {
            val dotColor = if (orderIdx == 0) startDotColor else activeDotColor
            drawCircle(
                color = dotColor.copy(alpha = 0.2f),
                radius = outerR,
                center = center,
            )
            drawCircle(
                color = dotColor,
                radius = innerR,
                center = center,
            )
        } else {
            drawCircle(
                color = ringColor,
                radius = outerR * 0.85f,
                center = center,
            )
            drawCircle(
                color = inactiveDotColor,
                radius = inactiveR,
                center = center,
            )
        }
    }
}

@Composable
fun PatternLockPad(
    selectedDots: List<Int>,
    onDotsChanged: (List<Int>) -> Unit,
    isBn: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val activeDotColor = MaterialTheme.colorScheme.primary
    val startDotColor = MaterialTheme.colorScheme.tertiary
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val ringColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var activeList by remember(selectedDots) { mutableStateOf(selectedDots) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (activeList.isEmpty()) {
                        if (isBn) "আঙুল টেনে বা ট্যাপ করে প্যাটার্ন আঁকুন" else "Drag or tap dots to draw pattern"
                    } else {
                        "${if (isBn) "প্যাটার্ন" else "Pattern"}: ${PatternLockUtils.formatPatternReadable(activeList)}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = if (activeList.isEmpty()) MaterialTheme.typography.labelMedium.fontFamily else JetBrainsMonoFontFamily,
                        fontWeight = if (activeList.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                    ),
                    color = if (activeList.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (activeList.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            activeList = emptyList()
                            dragPos = null
                            onDotsChanged(emptyList())
                        },
                        modifier = Modifier.testTag("pattern_lock_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = if (isBn) "মুছুন" else "Clear",
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isBn) " মুছুন" else " Clear",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(210.dp)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                    .testTag("pattern_lock_pad")
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val hit = hitTestDot(startOffset, size.width.toFloat(), size.height.toFloat())
                                activeList = if (hit != null) listOf(hit) else emptyList()
                                dragPos = startOffset
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pos = change.position
                                dragPos = pos
                                val hit = hitTestDot(pos, size.width.toFloat(), size.height.toFloat())
                                if (hit != null && hit !in activeList) {
                                    activeList = activeList + hit
                                }
                            },
                            onDragEnd = {
                                dragPos = null
                                onDotsChanged(activeList)
                            },
                            onDragCancel = {
                                dragPos = null
                                onDotsChanged(activeList)
                            },
                        )
                    }
                    .pointerInput(selectedDots) {
                        detectTapGestures { tapOffset ->
                            val hit = hitTestDot(tapOffset, size.width.toFloat(), size.height.toFloat())
                            if (hit != null && hit !in activeList) {
                                val next = activeList + hit
                                activeList = next
                                onDotsChanged(next)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(210.dp)) {
                    drawPatternGrid(
                        dots = activeList,
                        dragOffset = dragPos,
                        lineColor = lineColor,
                        activeDotColor = activeDotColor,
                        startDotColor = startDotColor,
                        inactiveDotColor = inactiveDotColor,
                        ringColor = ringColor,
                        compact = false,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isBn) {
                    "সবুজ/আলাদা ডটটি শুরুর পয়েন্ট (১–৯)"
                } else {
                    "Highlighted dot is the starting point (1–9)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun PatternLockPreview(
    dots: List<Int>,
    sizeDp: Dp = 140.dp,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val activeDotColor = MaterialTheme.colorScheme.primary
    val startDotColor = MaterialTheme.colorScheme.tertiary
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    val ringColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)

    Canvas(modifier = modifier.size(sizeDp)) {
        drawPatternGrid(
            dots = dots,
            dragOffset = null,
            lineColor = lineColor,
            activeDotColor = activeDotColor,
            startDotColor = startDotColor,
            inactiveDotColor = inactiveDotColor,
            ringColor = ringColor,
            compact = compact,
        )
    }
}

@Composable
fun PatternPreviewDialog(
    jobNumber: String,
    deviceModel: String,
    dots: List<Int>,
    isBn: Boolean,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBn) "প্যাটার্ন লক (#$jobNumber)" else "Pattern Lock (#$jobNumber)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = deviceModel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    PatternLockPreview(
                        dots = dots,
                        sizeDp = 200.dp,
                        compact = false,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                Text(
                    text = "${if (isBn) "ক্রম" else "Order"}: ${PatternLockUtils.formatPatternReadable(dots)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (isBn) "প্রিন্ট টোকেন কপিতেও এই প্যাটার্ন আঁকা থাকবে।" else "This visual pattern is also drawn on the printed token.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        },
    )
}
