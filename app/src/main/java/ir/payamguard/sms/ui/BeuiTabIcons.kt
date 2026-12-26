package ir.payamguard.sms.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun BeuiTabBarGlyph(
    item: MagnifyingDockItem,
    tint: Color,
    isSelected: Boolean = false,
    showStaticUnreadDot: Boolean = true,
    modifier: Modifier = Modifier
) {
    BeuiTabIcon(
        tabKey = item.key,
        pack = HomeTabBarIconPack.fromId(item.iconPackId),
        tint = tint,
        isSelected = isSelected,
        showStaticUnreadDot = showStaticUnreadDot,
        modifier = modifier
    )
}

@Composable
fun BeuiTabIcon(
    tabKey: String,
    pack: HomeTabBarIconPack,
    tint: Color,
    isSelected: Boolean = false,
    showStaticUnreadDot: Boolean = true,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val minDim = min(size.width, size.height)
        if (minDim <= 1f) return@Canvas
        val s = minDim / 24f
        val ox = (size.width - minDim) * 0.5f
        val oy = (size.height - minDim) * 0.5f

        fun pt(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)

        val vibrantHue = when (tabKey) {
            "ALL" -> Color(0xFF38BDF8)
            "UNREAD" -> Color(0xFF818CF8)
            "STARRED" -> Color(0xFFFBBF24)
            "SPAM" -> Color(0xFFFB7185)
            "ARCHIVE" -> Color(0xFF34D399)
            else -> Color(0xFF38BDF8)
        }
        val cutoutCol = if (tint.luminance() > 0.52f) Color(0xFF101218) else Color(0xFFFDFEFE)

        val primaryPath = buildBeuiPrimaryPath(tabKey, s, ox, oy)
        val detailPaths = buildBeuiDetailPaths(tabKey, s, ox, oy)
        val hasUnreadBadge = tabKey == "UNREAD" && showStaticUnreadDot
        val badgeCenter = pt(19.2f, 5.4f)
        val badgeRadius = 2.4f * s

        when (pack) {
            HomeTabBarIconPack.ADAPTIVE_MINIMAL -> {
                if (isSelected) {
                    drawPath(primaryPath, color = tint)
                    val innerCut = Stroke(width = 1.75f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    detailPaths.forEach { dp -> drawPath(dp, color = cutoutCol, style = innerCut) }
                    if (hasUnreadBadge) {
                        drawCircle(cutoutCol, badgeRadius * 1.32f, badgeCenter)
                        drawCircle(tint, badgeRadius * 0.90f, badgeCenter)
                    }
                } else {
                    val cleanStroke = Stroke(width = 1.78f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawPath(primaryPath, color = tint, style = cleanStroke)
                    detailPaths.forEach { dp -> drawPath(dp, color = tint, style = cleanStroke) }
                    if (hasUnreadBadge) {
                        drawCircle(tint, badgeRadius * 0.85f, badgeCenter)
                    }
                }
            }

            HomeTabBarIconPack.BLUEPRINT -> {
                val guideSquare = Stroke(width = 0.55f * s)
                val guideThin = Stroke(width = 0.45f * s)
                val guideAlpha = if (isSelected) 0.28f else 0.20f

                drawRoundRect(
                    color = tint.copy(alpha = guideAlpha),
                    topLeft = pt(2.2f, 2.2f),
                    size = Size(19.6f * s, 19.6f * s),
                    cornerRadius = CornerRadius(2.0f * s, 2.0f * s),
                    style = guideSquare
                )
                drawCircle(
                    color = tint.copy(alpha = guideAlpha * 0.72f),
                    radius = 9.4f * s,
                    center = pt(12f, 12f),
                    style = guideThin
                )
                drawLine(tint.copy(alpha = guideAlpha * 0.55f), pt(2.5f, 2.5f), pt(21.5f, 21.5f), strokeWidth = 0.42f * s)
                drawLine(tint.copy(alpha = guideAlpha * 0.55f), pt(21.5f, 2.5f), pt(2.5f, 21.5f), strokeWidth = 0.42f * s)
                val nodeCol = tint.copy(alpha = (guideAlpha * 1.9f).coerceAtMost(0.65f))
                drawCircle(nodeCol, 0.55f * s, pt(2.2f, 2.2f))
                drawCircle(nodeCol, 0.55f * s, pt(21.8f, 2.2f))
                drawCircle(nodeCol, 0.55f * s, pt(2.2f, 21.8f))
                drawCircle(nodeCol, 0.55f * s, pt(21.8f, 21.8f))

                drawPath(primaryPath, color = tint.copy(alpha = if (isSelected) 0.14f else 0.08f))
                val fgStroke = Stroke(width = 1.28f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(primaryPath, color = tint, style = fgStroke)
                detailPaths.forEach { dp -> drawPath(dp, color = tint, style = fgStroke) }
                if (hasUnreadBadge) {
                    drawCircle(tint.copy(alpha = 0.22f), badgeRadius * 1.3f, badgeCenter)
                    drawCircle(tint, badgeRadius * 0.78f, badgeCenter, style = fgStroke)
                }
            }

            HomeTabBarIconPack.METALLIC_GLASS -> {
                val baseStart = lerp(tint, Color.White, 0.42f).copy(alpha = 0.40f)
                val baseMid = lerp(tint, vibrantHue, if (isSelected) 0.35f else 0.18f).copy(alpha = 0.24f)
                val baseEnd = lerp(tint, Color.Black, 0.25f).copy(alpha = 0.46f)
                drawPath(
                    path = primaryPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(0.0f to baseStart, 0.50f to baseMid, 1.0f to baseEnd),
                        start = pt(2f, 2f),
                        end = pt(22f, 22f)
                    )
                )
                clipPath(primaryPath) {
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.50f), Color.Transparent),
                            start = pt(2f, 8f),
                            end = pt(18f, 2f)
                        ),
                        start = pt(0f, 11f),
                        end = pt(16f, 0f),
                        strokeWidth = 4.2f * s
                    )
                }
                val chromeRim = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = 0.92f),
                        0.45f to tint.copy(alpha = 0.92f),
                        0.75f to lerp(tint, Color.Gray, 0.35f),
                        1.0f to Color.White.copy(alpha = 0.78f)
                    ),
                    start = pt(2f, 2f),
                    end = pt(22f, 22f)
                )
                val rimStroke = Stroke(width = 1.45f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(primaryPath, brush = chromeRim, style = rimStroke)
                detailPaths.forEach { dp -> drawPath(dp, color = tint.copy(alpha = 0.92f), style = Stroke(1.30f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                if (hasUnreadBadge) {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White, vibrantHue), center = pt(18.5f, 4.7f), radius = badgeRadius * 1.4f),
                        radius = badgeRadius,
                        center = badgeCenter
                    )
                }
            }

            HomeTabBarIconPack.GLASS -> {
                drawPath(
                    path = primaryPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(tint, Color.White, 0.55f).copy(alpha = 0.34f),
                            tint.copy(alpha = 0.16f)
                        ),
                        startY = oy + 3f * s,
                        endY = oy + 21f * s
                    )
                )
                clipPath(primaryPath) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                            center = pt(7.5f, 6.5f),
                            radius = 9.5f * s
                        ),
                        radius = 9.5f * s,
                        center = pt(7.5f, 6.5f)
                    )
                }
                val glassBorder = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.85f), tint.copy(alpha = 0.88f), tint.copy(alpha = 0.48f)),
                    start = pt(3f, 3f),
                    end = pt(21f, 21f)
                )
                val gStroke = Stroke(width = 1.32f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(primaryPath, brush = glassBorder, style = gStroke)
                detailPaths.forEach { dp -> drawPath(dp, color = tint.copy(alpha = 0.85f), style = gStroke) }
                if (hasUnreadBadge) {
                    drawCircle(tint.copy(alpha = 0.32f), badgeRadius * 1.15f, badgeCenter)
                    drawCircle(tint, badgeRadius * 0.82f, badgeCenter, style = gStroke)
                }
            }

            HomeTabBarIconPack.DITHER -> {
                val bayer = arrayOf(
                    floatArrayOf(0.15f, 0.65f),
                    floatArrayOf(0.85f, 0.38f)
                )
                clipPath(primaryPath) {
                    val step = 1.55f
                    var gy = 3.0f
                    var rIdx = 0
                    while (gy <= 21.0f) {
                        var gx = 3.0f
                        var cIdx = 0
                        while (gx <= 21.0f) {
                            val tone = (((gx + gy) - 6f) / 34f).coerceIn(0.18f, 0.92f)
                            val threshold = bayer[rIdx and 1][cIdx and 1]
                            if (tone >= threshold * 0.78f) {
                                val dotSize = (0.72f + tone * 0.36f) * s
                                drawRect(
                                    color = tint.copy(alpha = 0.72f),
                                    topLeft = Offset(ox + gx * s - dotSize * 0.5f, oy + gy * s - dotSize * 0.5f),
                                    size = Size(dotSize, dotSize)
                                )
                            }
                            gx += step
                            cIdx++
                        }
                        gy += step
                        rIdx++
                    }
                }
                val dStroke = Stroke(width = 1.38f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(primaryPath, color = tint, style = dStroke)
                detailPaths.forEach { dp -> drawPath(dp, color = tint, style = dStroke) }
                if (hasUnreadBadge) drawCircle(tint, badgeRadius * 0.90f, badgeCenter)
            }

            HomeTabBarIconPack.OUTLINE -> {
                val oStroke = Stroke(width = 1.72f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(primaryPath, color = tint, style = oStroke)
                detailPaths.forEach { dp -> drawPath(dp, color = tint, style = oStroke) }
                if (hasUnreadBadge) drawCircle(tint, badgeRadius * 0.88f, badgeCenter)
            }

            HomeTabBarIconPack.SOLID -> {
                drawPath(primaryPath, color = tint)
                val innerCut = Stroke(width = 1.70f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                detailPaths.forEach { dp -> drawPath(dp, color = cutoutCol, style = innerCut) }
                if (hasUnreadBadge) {
                    drawCircle(cutoutCol, badgeRadius * 1.32f, badgeCenter)
                    drawCircle(tint, badgeRadius * 0.92f, badgeCenter)
                }
            }

            HomeTabBarIconPack.DUOTONE -> {
                drawPath(primaryPath, color = tint.copy(alpha = if (isSelected) 0.28f else 0.20f))
                val duoStroke = Stroke(width = 1.62f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(primaryPath, color = tint, style = duoStroke)
                detailPaths.forEach { dp -> drawPath(dp, color = tint, style = duoStroke) }
                if (hasUnreadBadge) drawCircle(tint, badgeRadius * 0.92f, badgeCenter)
            }

            HomeTabBarIconPack.STICKER -> {
                val stickerBorderCol = Color.White
                val stickerFill = if (isSelected) vibrantHue else lerp(vibrantHue, tint, 0.25f)
                drawPath(primaryPath, color = Color.Black.copy(alpha = 0.24f), style = Stroke(width = 4.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(primaryPath, color = stickerBorderCol, style = Stroke(width = 3.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(primaryPath, color = stickerFill)
                val innerWhite = Stroke(width = 1.55f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                detailPaths.forEach { dp -> drawPath(dp, color = Color.White, style = innerWhite) }
                if (hasUnreadBadge) {
                    drawCircle(stickerBorderCol, badgeRadius * 1.48f, badgeCenter)
                    drawCircle(Color(0xFFEF4444), badgeRadius * 0.96f, badgeCenter)
                }
            }

            HomeTabBarIconPack.CLAY -> {
                val clayLight = lerp(vibrantHue, Color.White, 0.58f)
                val clayMid = if (isSelected) vibrantHue else lerp(vibrantHue, tint, 0.30f)
                val clayDark = lerp(clayMid, Color.Black, 0.32f)
                drawPath(primaryPath, color = Color.Black.copy(alpha = 0.20f), style = Stroke(width = 2.0f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(
                    path = primaryPath,
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(0.0f to clayLight, 0.52f to clayMid, 1.0f to clayDark),
                        center = pt(8.2f, 7.6f),
                        radius = 15.5f * s
                    )
                )
                drawPath(
                    path = primaryPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.58f), Color.Transparent, Color.Black.copy(alpha = 0.22f)),
                        start = pt(3f, 3f),
                        end = pt(21f, 21f)
                    ),
                    style = Stroke(width = 1.15f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val clayDetail = Stroke(width = 1.55f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                detailPaths.forEach { dp -> drawPath(dp, color = Color.White.copy(alpha = 0.90f), style = clayDetail) }
                if (hasUnreadBadge) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFCA5A5), Color(0xFFEF4444), Color(0xFF991B1B)),
                            center = pt(18.5f, 4.7f),
                            radius = badgeRadius * 1.4f
                        ),
                        radius = badgeRadius * 1.05f,
                        center = badgeCenter
                    )
                }
            }
        }
    }
}

private fun buildBeuiPrimaryPath(tabKey: String, s: Float, ox: Float, oy: Float): Path {
    fun x(v: Float) = ox + v * s
    fun y(v: Float) = oy + v * s

    return Path().apply {
        when (tabKey) {
            "ALL" -> addRoundRect(RoundRect(Rect(x(3.2f), y(4.6f), x(20.8f), y(19.4f)), CornerRadius(3.2f * s, 3.2f * s)))
            "UNREAD" -> addRoundRect(RoundRect(Rect(x(3.0f), y(5.6f), x(20.4f), y(18.8f)), CornerRadius(2.8f * s, 2.8f * s)))
            "STARRED" -> {
                val cx = 12f; val cy = 12.3f; val outerR = 8.4f; val innerR = 3.9f
                for (i in 0 until 10) {
                    val angle = (-90.0 + i * 36.0) * PI / 180.0
                    val r = if (i % 2 == 0) outerR else innerR
                    val px = x(cx + (r * cos(angle)).toFloat())
                    val py = y(cy + (r * sin(angle)).toFloat())
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            "SPAM" -> addOval(Rect(x(3.8f), y(3.8f), x(20.2f), y(20.2f)))
            "ARCHIVE" -> {
                addRoundRect(RoundRect(Rect(x(3.0f), y(4.6f), x(21.0f), y(9.0f)), CornerRadius(1.7f * s, 1.7f * s)))
                addRoundRect(
                    RoundRect(
                        rect = Rect(x(4.4f), y(9.0f), x(19.6f), y(19.4f)),
                        bottomLeft = CornerRadius(2.4f * s, 2.4f * s),
                        bottomRight = CornerRadius(2.4f * s, 2.4f * s)
                    )
                )
            }
            else -> addRoundRect(RoundRect(Rect(x(3.5f), y(3.5f), x(20.5f), y(20.5f)), CornerRadius(4f * s, 4f * s)))
        }
    }
}

private fun buildBeuiDetailPaths(tabKey: String, s: Float, ox: Float, oy: Float): List<Path> {
    fun x(v: Float) = ox + v * s
    fun y(v: Float) = oy + v * s

    return when (tabKey) {
        "ALL" -> listOf(
            Path().apply {
                moveTo(x(3.5f), y(13.0f)); lineTo(x(8.6f), y(13.0f)); lineTo(x(9.9f), y(15.2f))
                lineTo(x(14.1f), y(15.2f)); lineTo(x(15.4f), y(13.0f)); lineTo(x(20.5f), y(13.0f))
            }
        )
        "UNREAD" -> listOf(
            Path().apply { moveTo(x(4.4f), y(7.6f)); lineTo(x(11.7f), y(12.8f)); lineTo(x(18.2f), y(8.2f)) }
        )
        "STARRED" -> emptyList()
        "SPAM" -> listOf(Path().apply { moveTo(x(6.5f), y(6.5f)); lineTo(x(17.5f), y(17.5f)) })
        "ARCHIVE" -> listOf(Path().apply { moveTo(x(9.4f), y(13.6f)); lineTo(x(14.6f), y(13.6f)) })
        else -> emptyList()
    }
}
