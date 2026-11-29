package ir.payamguard.sms.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChatPatternBackground(
    patternKey: String,
    isDark: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val baseBg = MaterialTheme.colorScheme.background
    val lineTint = if (isDark) accentColor.copy(alpha = 0.085f) else accentColor.copy(alpha = 0.14f)
    val softTint = if (isDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.055f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        val w = size.width
        val h = size.height

        when (patternKey) {
            "GEOMETRIC" -> {
                // Persian/Islamic subtle diamond & 8-point star lattice
                val step = 110f
                var y = 0f
                var row = 0
                while (y < h + step) {
                    var x = if (row % 2 == 0) 0f else step / 2f
                    while (x < w + step) {
                        val path = Path().apply {
                            moveTo(x, y - step * 0.36f)
                            lineTo(x + step * 0.36f, y)
                            lineTo(x, y + step * 0.36f)
                            lineTo(x - step * 0.36f, y)
                            close()
                        }
                        drawPath(path, color = lineTint, style = Stroke(width = 1.6f))
                        drawCircle(
                            color = softTint,
                            radius = step * 0.11f,
                            center = Offset(x, y),
                            style = Stroke(width = 1.2f)
                        )
                        x += step
                    }
                    y += step * 0.72f
                    row++
                }
            }

            "DOODLE" -> {
                // Modern messaging floating rings, stars, and mini chat bubbles
                val step = 140f
                var y = 40f
                var row = 0
                while (y < h + step) {
                    var x = if (row % 2 == 0) 35f else 105f
                    var col = 0
                    while (x < w + step) {
                        when ((row + col) % 3) {
                            0 -> {
                                drawCircle(
                                    color = lineTint,
                                    radius = 18f,
                                    center = Offset(x, y),
                                    style = Stroke(width = 2.2f)
                                )
                                drawCircle(
                                    color = softTint,
                                    radius = 6f,
                                    center = Offset(x + 28f, y - 16f)
                                )
                            }
                            1 -> {
                                val r = 14f
                                val p = Path().apply {
                                    moveTo(x, y - r)
                                    lineTo(x + r * 0.35f, y - r * 0.35f)
                                    lineTo(x + r, y)
                                    lineTo(x + r * 0.35f, y + r * 0.35f)
                                    lineTo(x, y + r)
                                    lineTo(x - r * 0.35f, y + r * 0.35f)
                                    lineTo(x - r, y)
                                    lineTo(x - r * 0.35f, y - r * 0.35f)
                                    close()
                                }
                                drawPath(p, color = lineTint, style = Stroke(width = 1.8f))
                            }
                            else -> {
                                drawRoundRect(
                                    color = softTint,
                                    topLeft = Offset(x - 16f, y - 10f),
                                    size = androidx.compose.ui.geometry.Size(32f, 20f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                                    style = Stroke(width = 1.8f)
                                )
                            }
                        }
                        x += step
                        col++
                    }
                    y += step * 0.85f
                    row++
                }
            }

            "AURORA" -> {
                // 2026 Ambient Mesh / Aurora Gradient
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = if (isDark) 0.22f else 0.25f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.2f),
                        radius = w * 0.85f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF38BDF8).copy(alpha = if (isDark) 0.16f else 0.18f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.55f),
                        radius = w * 0.8f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFC084FC).copy(alpha = if (isDark) 0.14f else 0.16f), Color.Transparent),
                        center = Offset(w * 0.35f, h * 0.88f),
                        radius = w * 0.75f
                    )
                )
            }

            "TOPO" -> {
                // Smooth topographic contour waves
                val waveCount = 14
                for (i in 0 until waveCount) {
                    val baseY = (h / waveCount) * i + 20f
                    val path = Path()
                    var x = 0f
                    path.moveTo(0f, baseY)
                    while (x <= w + 20f) {
                        val rad = (x / w) * 2.0 * PI + i * 0.6
                        val offsetY = (sin(rad) * 24f + cos(rad * 1.7) * 12f).toFloat()
                        path.lineTo(x, baseY + offsetY)
                        x += 24f
                    }
                    drawPath(path, color = if (i % 2 == 0) lineTint else softTint, style = Stroke(width = 1.7f))
                }
            }

            "GRID" -> {
                // Minimal 2026 dot-matrix grid
                val step = 56f
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        drawCircle(color = lineTint, radius = 2.2f, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }

            else -> {
                // "NONE" -> Clean solid background
            }
        }
    }
}
