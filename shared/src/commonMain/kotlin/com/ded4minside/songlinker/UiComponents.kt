package com.ded4minside.songlinker

import androidx.compose.foundation.Canvas as DrawCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class UiGlyph {
    BRAND, HOME, LINKS, SETTINGS, PLAY, STOP, DISC, ACTIVITY, CHECK, PLUS, SEARCH, BACK, ARROW, MUSIC
}

/** Small line icons drawn at a consistent optical size on both platforms. */
@Composable
internal fun SongIcon(glyph: UiGlyph, color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    DrawCanvas(modifier) {
        val scale = size.minDimension / 24f
        fun point(x: Float, y: Float) = Offset(x * scale, y * scale)
        fun line(x: Float, y: Float, xx: Float, yy: Float) {
            drawLine(color, point(x, y), point(xx, yy), 1.8f * scale, cap = StrokeCap.Round)
        }
        fun ring(x: Float, y: Float, radius: Float) {
            drawCircle(color, radius * scale, point(x, y), style = Stroke(1.8f * scale))
        }
        fun path(vararg points: Pair<Float, Float>) {
            val shape = Path()
            points.forEachIndexed { index, p ->
                if (index == 0) shape.moveTo(p.first * scale, p.second * scale)
                else shape.lineTo(p.first * scale, p.second * scale)
            }
            drawPath(shape, color, style = Stroke(1.8f * scale, cap = StrokeCap.Round))
        }
        when (glyph) {
            UiGlyph.BRAND -> {
                ring(7f, 15f, 4.5f)
                ring(17f, 9f, 4.5f)
                line(10.8f, 12.6f, 13.1f, 11.4f)
                drawCircle(color, 1.2f * scale, point(7f, 15f))
                drawCircle(color, 1.2f * scale, point(17f, 9f))
            }
            UiGlyph.HOME -> {
                path(3f to 11f, 12f to 4f, 21f to 11f)
                path(6f to 10f, 6f to 20f, 18f to 20f, 18f to 10f)
                path(10f to 20f, 10f to 14f, 14f to 14f, 14f to 20f)
            }
            UiGlyph.LINKS -> {
                ring(7f, 15f, 4.5f)
                ring(17f, 9f, 4.5f)
                line(10.8f, 12.6f, 13.2f, 11.4f)
            }
            UiGlyph.SETTINGS -> {
                line(4f, 7f, 20f, 7f)
                line(4f, 17f, 20f, 17f)
                ring(9f, 7f, 2.6f)
                ring(15f, 17f, 2.6f)
            }
            UiGlyph.PLAY -> path(8f to 5f, 19f to 12f, 8f to 19f, 8f to 5f)
            UiGlyph.STOP -> {
                path(6f to 6f, 18f to 6f, 18f to 18f, 6f to 18f, 6f to 6f)
            }
            UiGlyph.DISC -> {
                ring(12f, 12f, 9f)
                ring(12f, 12f, 2.6f)
                line(6f, 11f, 8f, 7f)
            }
            UiGlyph.ACTIVITY -> path(2f to 12f, 6f to 12f, 9f to 5f, 13f to 19f, 17f to 9f, 22f to 9f)
            UiGlyph.CHECK -> path(4f to 12f, 9f to 17f, 20f to 6f)
            UiGlyph.PLUS -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }
            UiGlyph.SEARCH -> {
                ring(10f, 10f, 6f)
                line(14.5f, 14.5f, 20f, 20f)
            }
            UiGlyph.BACK -> {
                line(5f, 12f, 19f, 12f)
                path(11f to 6f, 5f to 12f, 11f to 18f)
            }
            UiGlyph.ARROW -> {
                line(5f, 12f, 19f, 12f)
                path(13f to 6f, 19f to 12f, 13f to 18f)
            }
            UiGlyph.MUSIC -> {
                line(10f, 17f, 10f, 6f)
                line(10f, 6f, 19f, 4f)
                line(19f, 4f, 19f, 15f)
                ring(7f, 18f, 3f)
                ring(16f, 16f, 3f)
            }
        }
    }
}

@Composable
internal fun BrandMark(modifier: Modifier = Modifier.size(42.dp)) {
    Box(modifier.background(PrimaryFill, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        SongIcon(UiGlyph.BRAND, OnPrimary, Modifier.size(27.dp))
    }
}

@Composable
internal fun ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: UiGlyph? = null,
    secondary: Boolean = false,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(13.dp)
    val foreground = if (!enabled) MutedInk else if (secondary) Ink else OnPrimary
    val background = if (!enabled) Subtle else if (secondary) Card else PrimaryFill
    Row(
        modifier = modifier.heightIn(min = 48.dp)
            .background(background, shape)
            .border(1.dp, if (secondary) Outline else background, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (glyph != null) SongIcon(glyph, foreground, Modifier.size(18.dp))
        Text(label, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier.background(Card, shape).border(1.dp, Outline, shape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
internal fun PageHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MutedInk, fontSize = 15.sp, lineHeight = 21.sp)
    }
}

/** Original vector artwork for the dashboard, scaled to the available space. */
@Composable
internal fun RecordArtwork(modifier: Modifier = Modifier) {
    val ink = HeroInk
    val accent = Sage
    DrawCanvas(modifier) {
        val sx = size.width / 220f
        val sy = size.height / 150f
        val scale = minOf(sx, sy)
        fun at(x: Float, y: Float) = Offset(x * sx, y * sy)
        val first = at(66f, 84f)
        val second = at(160f, 62f)
        drawCircle(ink.copy(alpha = 0.10f), 48f * scale, first)
        drawCircle(ink.copy(alpha = 0.16f), 36f * scale, second)
        for (radius in listOf(43f, 36f, 29f, 22f)) {
            drawCircle(ink.copy(alpha = 0.38f), radius * scale, first, style = Stroke(1.2f * scale))
        }
        for (radius in listOf(31f, 25f, 19f)) {
            drawCircle(ink.copy(alpha = 0.38f), radius * scale, second, style = Stroke(1.2f * scale))
        }
        drawCircle(accent, 13f * scale, first)
        drawCircle(accent, 11f * scale, second)
        drawCircle(ink, 3f * scale, first)
        drawCircle(ink, 3f * scale, second)
        val connection = Path().apply {
            moveTo(86f * sx, 65f * sy)
            cubicTo(104f * sx, 34f * sy, 126f * sx, 32f * sy, 139f * sx, 47f * sy)
        }
        drawPath(connection, ink.copy(alpha = 0.7f), style = Stroke(2f * scale, cap = StrokeCap.Round))
        drawCircle(ink.copy(alpha = 0.55f), 2f * scale, at(105f, 39f))
        drawCircle(ink.copy(alpha = 0.55f), 2f * scale, at(122f, 38f))
    }
}
