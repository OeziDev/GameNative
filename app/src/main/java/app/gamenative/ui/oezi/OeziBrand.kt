/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val OeziTurquoise = Color(0xFF2DD4BF)

/** Text and signs on [OeziTurquoise]. */
internal val OnTurquoise = Color(0xFF06231F)

/**
 * The OeziPlay mark: an Ö with a play triangle. [sweep] below 1 draws only that share of the
 * ring, so the same mark doubles as a progress ring.
 */
@Composable
internal fun OeziMark(
    size: Dp,
    modifier: Modifier = Modifier,
    ring: Color = Color.White,
    play: Color = OeziTurquoise,
    sweep: Float = 1f,
) {
    Canvas(modifier = modifier.size(size)) {
        // Drawn on a 56 unit grid: ring centre (28, 33), radius 19.5; dots above it.
        val u = this.size.minDimension / 56f
        val center = Offset(28f * u, 33f * u)
        val radius = 18.5f * u
        val stroke = 6.5f * u
        if (sweep < 1f) {
            drawCircle(color = ring.copy(alpha = ring.alpha * 0.22f), radius = radius, center = center, style = Stroke(stroke))
            drawArc(
                color = ring,
                startAngle = -90f,
                sweepAngle = 360f * sweep.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        } else {
            drawCircle(color = ring, radius = radius, center = center, style = Stroke(stroke))
        }
        drawCircle(color = ring, radius = 4.2f * u, center = Offset(19.5f * u, 5.6f * u))
        drawCircle(color = ring, radius = 4.2f * u, center = Offset(36.5f * u, 5.6f * u))
        val triangle = Path().apply {
            moveTo(24.4f * u, 26.4f * u)
            lineTo(35.6f * u, 33f * u)
            lineTo(24.4f * u, 39.6f * u)
            close()
        }
        drawPath(triangle, play, style = Fill)
        drawPath(triangle, play, style = Stroke(2.6f * u, join = StrokeJoin.Round))
    }
}

@Composable
internal fun OeziWordmark(
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = color)) { append("Oezi") }
            withStyle(SpanStyle(color = OeziTurquoise)) { append("Play") }
        },
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = 0.sp,
        ),
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

@Composable
internal fun OeziBrandRow(markSize: Dp, fontSize: TextUnit, modifier: Modifier = Modifier, sweep: Float = 1f) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(markSize / 4 + 2.dp),
    ) {
        OeziMark(size = markSize, sweep = sweep)
        OeziWordmark(fontSize = fontSize)
    }
}
