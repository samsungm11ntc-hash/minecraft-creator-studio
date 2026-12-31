package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.core.PixelTextureUtils
import com.example.core.TEXTURE_SIZE

/**
 * Renders a true isometric 3D Minecraft block mapped pixel-by-pixel from 16x16 texture matrices.
 * Supports full_block, slab, pillar, and glow_cube geometry plus real-time light emission halo.
 */
@Composable
fun IsometricBlockCanvas(
    topPixels: IntArray,
    leftPixels: IntArray,
    rightPixels: IntArray,
    geometryType: String = "full_block",
    lightEmission: Int = 0,
    glowColorHex: String = "#2CE574",
    rotated: Boolean = false,
    showWireframe: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val cx = w / 2f
        val cy = h / 2f + h * 0.03f
        val radius = minOf(w, h) * 0.36f
        val isoX = radius * 0.88f
        val isoY = radius * 0.48f
        val fullHeight = radius * 1.04f
        val sideHeight = when (geometryType) {
            "slab" -> fullHeight * 0.52f
            "pillar" -> fullHeight * 1.12f
            else -> fullHeight
        }
        val xScale = if (geometryType == "pillar") 0.78f else 1.0f
        val dx = isoX * xScale
        val dy = isoY * xScale

        val verticalShift = if (geometryType == "slab") fullHeight * 0.24f else 0f

        // Top diamond corners (centered around topY)
        val topCenterY = cy - sideHeight * 0.48f + verticalShift
        val pTop = Offset(cx, topCenterY - dy)
        val pRight = Offset(cx + dx, topCenterY)
        val pFront = Offset(cx, topCenterY + dy)
        val pLeft = Offset(cx - dx, topCenterY)

        // Bottom corners
        val pRightBot = Offset(pRight.x, pRight.y + sideHeight)
        val pFrontBot = Offset(pFront.x, pFront.y + sideHeight)
        val pLeftBot = Offset(pLeft.x, pLeft.y + sideHeight)

        // Subtle emissive light halo when lightEmission > 0
        if (lightEmission > 0) {
            val glowArgb = PixelTextureUtils.parseHexColor(glowColorHex, 0xFF2CE574.toInt())
            val alpha = ((lightEmission / 15f) * 0.48f).coerceIn(0.08f, 0.50f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(glowArgb).copy(alpha = alpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius * 1.42f
                ),
                radius = radius * 1.42f,
                center = Offset(cx, cy)
            )
        } else {
            // Soft grounded shadow
            drawOval(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(cx - dx * 0.9f, pFrontBot.y - dy * 0.35f),
                size = androidx.compose.ui.geometry.Size(dx * 1.8f, dy * 0.95f)
            )
        }

        val leftTex = if (rotated) rightPixels else leftPixels
        val rightTex = if (rotated) leftPixels else rightPixels
        val shadeBoost = if (lightEmission > 0) 1f + (lightEmission / 15f) * 0.16f else 1f

        // Draw Top face
        drawTexturedQuad(
            pixels = topPixels,
            o = pLeft,
            uVec = pTop - pLeft,
            vVec = pFront - pLeft,
            shadeFactor = (1.04f * shadeBoost).coerceAtMost(1.22f)
        )
        // Draw Left face
        drawTexturedQuad(
            pixels = leftTex,
            o = pLeft,
            uVec = pFront - pLeft,
            vVec = pLeftBot - pLeft,
            shadeFactor = (0.86f * shadeBoost).coerceAtMost(1.12f)
        )
        // Draw Right face
        drawTexturedQuad(
            pixels = rightTex,
            o = pFront,
            uVec = pRight - pFront,
            vVec = pFrontBot - pFront,
            shadeFactor = (0.70f * shadeBoost).coerceAtMost(1.04f)
        )

        if (geometryType == "glow_cube") {
            val coreColor = Color(PixelTextureUtils.parseHexColor(glowColorHex, 0xFF2CE574.toInt()))
            val outlinePath = Path().apply {
                moveTo(pTop.x, pTop.y)
                lineTo(pRight.x, pRight.y)
                lineTo(pRightBot.x, pRightBot.y)
                lineTo(pFrontBot.x, pFrontBot.y)
                lineTo(pLeftBot.x, pLeftBot.y)
                lineTo(pLeft.x, pLeft.y)
                close()
            }
            drawPath(outlinePath, color = coreColor.copy(alpha = 0.75f), style = Stroke(width = 2.4f))
        } else if (showWireframe) {
            val wireColor = Color.White.copy(alpha = 0.4f)
            val outline = Path().apply {
                moveTo(pTop.x, pTop.y)
                lineTo(pRight.x, pRight.y)
                lineTo(pRightBot.x, pRightBot.y)
                lineTo(pFrontBot.x, pFrontBot.y)
                lineTo(pLeftBot.x, pLeftBot.y)
                lineTo(pLeft.x, pLeft.y)
                close()
            }
            drawPath(outline, color = wireColor, style = Stroke(width = 1.6f))
            drawLine(wireColor, pLeft, pFront, strokeWidth = 1.2f)
            drawLine(wireColor, pFront, pRight, strokeWidth = 1.2f)
            drawLine(wireColor, pFront, pFrontBot, strokeWidth = 1.2f)
        }
    }
}

private fun DrawScope.drawTexturedQuad(
    pixels: IntArray,
    o: Offset,
    uVec: Offset,
    vVec: Offset,
    shadeFactor: Float
) {
    val n = TEXTURE_SIZE.toFloat()
    val path = Path()
    // Slight expansion avoids hairline anti-aliasing gaps between adjacent pixels
    val pad = 0.035f
    for (py in 0 until TEXTURE_SIZE) {
        val v0 = (py - pad) / n
        val v1 = (py + 1f + pad) / n
        for (px in 0 until TEXTURE_SIZE) {
            val rawColor = pixels.getOrElse(py * TEXTURE_SIZE + px) { 0xFF334155.toInt() }
            if (((rawColor ushr 24) and 0xFF) < 16) continue
            val u0 = (px - pad) / n
            val u1 = (px + 1f + pad) / n
            val shaded = PixelTextureUtils.shadeColor(rawColor, shadeFactor)

            val p00 = Offset(o.x + uVec.x * u0 + vVec.x * v0, o.y + uVec.y * u0 + vVec.y * v0)
            val p10 = Offset(o.x + uVec.x * u1 + vVec.x * v0, o.y + uVec.y * u1 + vVec.y * v0)
            val p11 = Offset(o.x + uVec.x * u1 + vVec.x * v1, o.y + uVec.y * u1 + vVec.y * v1)
            val p01 = Offset(o.x + uVec.x * u0 + vVec.x * v1, o.y + uVec.y * u0 + vVec.y * v1)

            path.reset()
            path.moveTo(p00.x, p00.y)
            path.lineTo(p10.x, p10.y)
            path.lineTo(p11.x, p11.y)
            path.lineTo(p01.x, p01.y)
            path.close()
            drawPath(path = path, color = Color(shaded))
        }
    }
}
