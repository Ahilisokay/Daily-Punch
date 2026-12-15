package com.daily.punch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daily.punch.ui.theme.DailyColors

internal enum class Glyph {
    Back,
    Left,
    Right,
}

@Composable
internal fun CircleGlyphButton(
    contentDescription: String,
    glyph: Glyph,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(DailyColors.Charcoal)
            .border(1.dp, DailyColors.Hairline, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        GlyphCanvas(
            glyph = glyph,
            color = DailyColors.OffWhite,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
internal fun PlainGlyphButton(
    contentDescription: String,
    glyph: Glyph,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        GlyphCanvas(
            glyph = glyph,
            color = if (enabled) DailyColors.OffWhite else DailyColors.Future,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun GlyphCanvas(
    glyph: Glyph,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val width = size.width
        val height = size.height
        val path = Path()

        when (glyph) {
            Glyph.Back -> {
                drawLine(
                    color = color,
                    start = Offset(width * 0.14f, height * 0.5f),
                    end = Offset(width * 0.88f, height * 0.5f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                path.moveTo(width * 0.42f, height * 0.14f)
                path.lineTo(width * 0.14f, height * 0.5f)
                path.lineTo(width * 0.42f, height * 0.86f)
            }

            Glyph.Left -> {
                path.moveTo(width * 0.64f, height * 0.14f)
                path.lineTo(width * 0.34f, height * 0.5f)
                path.lineTo(width * 0.64f, height * 0.86f)
            }

            Glyph.Right -> {
                path.moveTo(width * 0.36f, height * 0.14f)
                path.lineTo(width * 0.66f, height * 0.5f)
                path.lineTo(width * 0.36f, height * 0.86f)
            }
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
