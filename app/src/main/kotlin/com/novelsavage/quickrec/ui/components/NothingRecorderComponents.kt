package com.novelsavage.quickrec.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelsavage.quickrec.data.AudioInputOption
import com.novelsavage.quickrec.data.MicPreference
import com.novelsavage.quickrec.recording.AudioInputMonitor
import com.novelsavage.quickrec.ui.theme.ActiveGreen
import com.novelsavage.quickrec.ui.theme.RecordRed
import com.novelsavage.quickrec.ui.theme.TextPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val DOT_PATTERNS: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
    ':' to listOf("00", "00", "11", "00", "11", "00", "00"),
    '.' to listOf("00", "00", "00", "00", "00", "11", "11"),
)

@Composable
fun DotMatrixClock(
    text: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val dotColor = if (isActive) TextPrimary else Color(0xFF4E4E4E)
    Canvas(modifier = modifier) {
        val chars = text.toCharArray()
        var totalCols = 0
        chars.forEachIndexed { idx, ch ->
            val pat = DOT_PATTERNS[ch] ?: DOT_PATTERNS.getValue('0')
            totalCols += pat[0].length
            if (idx < chars.lastIndex) totalCols += 1
        }
        val rows = 7
        if (totalCols <= 0) return@Canvas

        val pitch = min(size.width / (totalCols + 1f), size.height / (rows + 1f))
        val radius = max(1.4f, pitch * 0.34f)
        val startX = (size.width - totalCols * pitch) / 2f + pitch * 0.5f
        val startY = (size.height - rows * pitch) / 2f + pitch * 0.5f

        var colCursor = 0
        for (ch in chars) {
            val pat = DOT_PATTERNS[ch] ?: DOT_PATTERNS.getValue('0')
            val cols = pat[0].length
            for (r in 0 until rows) {
                val rowStr = pat[r]
                for (c in 0 until cols) {
                    if (rowStr[c] == '1') {
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(
                                x = startX + (colCursor + c) * pitch,
                                y = startY + r * pitch,
                            ),
                        )
                    }
                }
            }
            colCursor += cols + 1
        }
    }
}

@Composable
fun ThinHorizontalWaveform(
    samples: List<Float>,
    isRecording: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetLive = if (isRecording) (samples.lastOrNull() ?: 0f).coerceIn(0f, 1f) else 0f
    val liveLevel by animateFloatAsState(
        targetValue = targetLive,
        animationSpec = tween(durationMillis = 48),
        label = "waveform_live_level",
    )

    Canvas(modifier = modifier) {
        val midX = size.width / 2f
        val midY = size.height / 2f

        if (!isRecording) {
            drawLine(
                color = Color(0x26FFFFFF),
                start = Offset(16.dp.toPx(), midY),
                end = Offset(size.width - 16.dp.toPx(), midY),
                strokeWidth = 1.dp.toPx(),
            )
            drawCircle(
                color = RecordRed,
                radius = 2.5.dp.toPx(),
                center = Offset(midX, midY),
            )
            return@Canvas
        }

        val horizontalPadding = 8.dp.toPx()
        val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(10f)
        val barPitch = 5.5.dp.toPx()
        val barCount = (usableWidth / barPitch).toInt().coerceIn(16, 48)
        val barWidth = 2.2.dp.toPx()
        val minDotH = 2.5.dp.toPx()
        val maxBarH = max(minDotH, size.height * 0.94f)
        val startX = (size.width - (barCount - 1) * barPitch) / 2f
        val historyOffset = (samples.size - barCount).coerceAtLeast(0)
        val fadeCount = (barCount * 0.20f).coerceAtLeast(1f)

        for (i in 0 until barCount) {
            val isLiveBar = i == barCount - 1
            val sample = when {
                isLiveBar -> liveLevel
                samples.isEmpty() -> 0f
                else -> samples[(historyOffset + i).coerceIn(0, samples.lastIndex)].coerceIn(0f, 1f)
            }
            val barH = if (sample < 0.03f) {
                minDotH
            } else {
                minDotH + sample * (maxBarH - minDotH)
            }
            val fadeAlpha = if (i < fadeCount) {
                0.28f + 0.72f * (i.toFloat() / fadeCount)
            } else {
                1f
            }
            val barColor = when {
                isLiveBar -> RecordRed
                sample < 0.03f -> TextPrimary.copy(alpha = 0.27f * fadeAlpha)
                else -> TextPrimary.copy(alpha = fadeAlpha)
            }
            val x = startX + i * barPitch - barWidth / 2f

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, midY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun RecordTriggerButton(
    isRecording: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 28.dp else 56.dp,
        label = "rec_inner_size",
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 7.dp else 28.dp,
        label = "rec_inner_corner",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = isRecording,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 36.dp),
        ) {
            Surface(
                onClick = onCancel,
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, Color(0x40FFFFFF)),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "✕",
                        color = Color(0xCCFFFFFF),
                        fontSize = 15.sp,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .border(BorderStroke(1.dp, Color(0x4DFFFFFF)), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(innerSize)
                    .clip(RoundedCornerShape(innerCorner))
                    .background(RecordRed),
            )
        }
    }
}

@Composable
fun MicQuickRow(
    availableInputs: List<AudioInputOption>,
    selectedPref: MicPreference,
    activeMicName: String,
    activeMicIsExternal: Boolean,
    isRecording: Boolean,
    onSelectPref: (MicPreference) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isRecording) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (activeMicIsExternal) ActiveGreen else Color(0xB3FFFFFF)),
                )
                Text(
                    text = activeMicName,
                    fontSize = 12.sp,
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        return
    }

    val uniqueOptions = buildList {
        availableInputs.firstOrNull { it.preference == MicPreference.BUILTIN }?.let { add(it) }
        availableInputs.firstOrNull { it.preference == MicPreference.BLUETOOTH }?.let { add(it) }
        availableInputs.firstOrNull { it.preference == MicPreference.EXTERNAL }?.let { add(it) }
    }

    val resolved = AudioInputMonitor.resolveDisplayOption(availableInputs, selectedPref)

    if (uniqueOptions.size <= 1) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = resolved.name,
                fontSize = 12.sp,
                color = Color(0x88FFFFFF),
            )
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            uniqueOptions.forEach { option ->
                val isSelected = option.preference == resolved.preference && option.name == resolved.name
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSelectPref(option.preference) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (option.isExternal && isSelected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ActiveGreen),
                        )
                    }
                    Text(
                        text = option.name,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) TextPrimary else Color(0x59FFFFFF),
                    )
                }
            }
        }
    }
}

@Composable
fun TwoLineMenuIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xCCFFFFFF),
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val stroke = 1.6.dp.toPx()
        val left = 2.dp.toPx()
        val right = size.width - 2.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(left, size.height * 0.34f),
            end = Offset(right, size.height * 0.34f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(left, size.height * 0.66f),
            end = Offset(right, size.height * 0.66f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun GearIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xCCFFFFFF),
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = 1.5.dp.toPx()
        val innerR = size.minDimension * 0.17f
        val bodyR = size.minDimension * 0.31f
        val toothOuterR = size.minDimension * 0.43f

        drawCircle(
            color = tint,
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = tint,
            radius = bodyR,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        for (i in 0 until 8) {
            val angle = (i * 45.0) * (PI / 180.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = tint,
                start = Offset(cx + cosA * bodyR, cy + sinA * bodyR),
                end = Offset(cx + cosA * toothOuterR, cy + sinA * toothOuterR),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
