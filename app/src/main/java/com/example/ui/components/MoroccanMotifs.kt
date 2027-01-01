package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrassGold
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EightPointStar(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = BrassGold,
    strokeWidth: Float = 1.6f,
    filled: Boolean = false
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = minOf(cx, cy) * 0.88f
        for (rotationDeg in listOf(0f, 45f)) {
            val path = Path()
            for (i in 0..3) {
                val angle = Math.toRadians((rotationDeg + i * 90f).toDouble())
                val x = cx + (radius * cos(angle)).toFloat()
                val y = cy + (radius * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            if (filled) drawPath(path = path, color = color)
            else drawPath(path = path, color = color, style = Stroke(width = strokeWidth))
        }
    }
}
