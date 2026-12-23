package com.waslayn.wallet.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.waslayn.wallet.ui.theme.BlueLight
import com.waslayn.wallet.ui.theme.Mint
import com.waslayn.wallet.ui.theme.RiverBlue
import com.waslayn.wallet.ui.theme.Teal

/**
 * The approved A mark, redrawn from design/WASLAYN/Logos/mark.svg.
 * The arrow always points up and to the right — it is never mirrored
 * between RTL and LTR. ViewBox 809 x 402.
 */
object WaslaynMarkPaths {
    fun receivePath(scale: Float, offsetX: Float, offsetY: Float): Path {
        val p = Path()
        val pts = listOf(
            1f to 10.5f, 170.5f to 10.5f, 322f to 271.5f, 407f to 256.5f,
            305.8f to 400.5f, 231f to 400.5f,
        )
        pts.forEachIndexed { i, (x, y) ->
            val px = offsetX + x * scale
            val py = offsetY + y * scale
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        return p
    }

    fun sendPath(scale: Float, offsetX: Float, offsetY: Float): Path {
        val p = Path()
        val pts = listOf(
            296f to 238f, 407f to 78f, 521f to 234f, 615f to 93f, 579f to 69f,
            807.5f to 0.5f, 781.5f to 196f, 736f to 162.5f, 593.5f to 400.5f,
            504.5f to 400.5f, 407f to 256.5f, 316f to 282f,
        )
        pts.forEachIndexed { i, (x, y) ->
            val px = offsetX + x * scale
            val py = offsetY + y * scale
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        return p
    }
}

@Composable
fun WaslaynMark(
    modifier: Modifier = Modifier,
    /** 0f..1f reveal of the teal (receive) path, top to bottom. */
    receiveProgress: Float = 1f,
    /** 0f..1f reveal of the blue (send) path, left to right. */
    sendProgress: Float = 1f,
) {
    val density = LocalDensity.current
    Canvas(modifier.aspectRatio(809f / 402f)) {
        val scale = size.width / 809f
        val tealBrush = Brush.linearGradient(
            start = Offset(378f * scale, 284f * scale),
            end = Offset(472f * scale, 678f * scale),
            colors = listOf(Mint, Color(0xFF45EDC5), Teal),
        )
        val blueBrush = Brush.linearGradient(
            start = Offset(723f * scale, 295f * scale),
            end = Offset(827f * scale, 675f * scale),
            colors = listOf(BlueLight, Color(0xFF769FFF), Color(0xFF3977FF), RiverBlue),
        )
        if (receiveProgress > 0f) {
            clipRect(right = size.width, bottom = size.height * receiveProgress.coerceIn(0f, 1f)) {
                drawPath(WaslaynMarkPaths.receivePath(scale, 0f, 0f), tealBrush)
            }
        }
        if (sendProgress > 0f) {
            // Reveal from the join point (x ~0.366 of viewBox) toward the arrow head.
            val p = sendProgress.coerceIn(0f, 1f)
            clipRect(right = size.width * (0.366f + 0.634f * p)) {
                drawPath(WaslaynMarkPaths.sendPath(scale, 0f, 0f), blueBrush)
            }
        }
        // Join glow at the crossing point.
        val glowAlpha = if (receiveProgress >= 1f && sendProgress >= 1f) 0.35f else 0f
        if (glowAlpha > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1552EE).copy(alpha = glowAlpha), Color.Transparent),
                    center = Offset(525f * scale, 549f * scale),
                    radius = 108f * scale,
                ),
                radius = 108f * scale,
                center = Offset(525f * scale, 549f * scale),
            )
        }
    }
}

@Composable
fun WaslaynMarkSized(width: Dp, modifier: Modifier = Modifier) {
    WaslaynMark(modifier = modifier.fillMaxWidth().then(Modifier))
}
