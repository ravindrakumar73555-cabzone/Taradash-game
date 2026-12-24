package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.game.ActiveBug
import com.example.game.Direction
import com.example.game.GameSnapshot
import com.example.game.GridPos
import com.example.game.TileType
import com.example.game.WorldId
import com.example.ui.theme.AquaMint
import com.example.ui.theme.BerryViolet
import com.example.ui.theme.CitadelTileA
import com.example.ui.theme.CitadelTileB
import com.example.ui.theme.CitadelWallSide
import com.example.ui.theme.CitadelWallTop
import com.example.ui.theme.CoralPop
import com.example.ui.theme.LagoonTileA
import com.example.ui.theme.LagoonTileB
import com.example.ui.theme.LagoonWallSide
import com.example.ui.theme.LagoonWallTop
import com.example.ui.theme.MeadowTileA
import com.example.ui.theme.MeadowTileB
import com.example.ui.theme.MeadowWallSide
import com.example.ui.theme.MeadowWallTop
import com.example.ui.theme.SkyPulse
import com.example.ui.theme.SunGold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class BoardPalette(
    val wallTop: Color,
    val wallSide: Color,
    val tileA: Color,
    val tileB: Color
)

@Composable
fun GameBoardCanvas(
    snapshot: GameSnapshot,
    modifier: Modifier = Modifier
) {
    val popupPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(6f, 0f, 3f, android.graphics.Color.BLACK)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val level = snapshot.level
        val palette = when (level.world) {
            WorldId.SUNNY_MEADOW -> BoardPalette(MeadowWallTop, MeadowWallSide, MeadowTileA, MeadowTileB)
            WorldId.CORAL_LAGOON -> BoardPalette(LagoonWallTop, LagoonWallSide, LagoonTileA, LagoonTileB)
            WorldId.STARLIGHT_CITADEL -> BoardPalette(CitadelWallTop, CitadelWallSide, CitadelTileA, CitadelTileB)
        }

        val pad = min(size.width, size.height) * 0.035f
        val availW = size.width - pad * 2f
        val availH = size.height - pad * 2f
        val cell = min(availW / level.width, availH / level.height)
        val boardW = cell * level.width
        val boardH = cell * level.height

        val shakeAmp = snapshot.shakeIntensity * cell * 0.14f
        val shakeX = sin(snapshot.tickTimeSec * 72f) * shakeAmp
        val shakeY = cos(snapshot.tickTimeSec * 85f) * shakeAmp

        val originX = (size.width - boardW) * 0.5f + shakeX
        val originY = (size.height - boardH) * 0.5f + shakeY

        // Soft board halo/frame
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(originX - cell * 0.1f, originY - cell * 0.05f),
            size = Size(boardW + cell * 0.2f, boardH + cell * 0.22f),
            cornerRadius = CornerRadius(cell * 0.36f)
        )

        // 1. Floor tiles & special tile markings
        for (y in 0 until level.height) {
            for (x in 0 until level.width) {
                val tx = originX + x * cell
                val ty = originY + y * cell
                val tile = snapshot.tileAt(x, y)
                val baseColor = if ((x + y) % 2 == 0) palette.tileA else palette.tileB

                // Base floor
                drawRoundRect(
                    color = baseColor,
                    topLeft = Offset(tx + 1f, ty + 1f),
                    size = Size(cell - 2f, cell - 2f),
                    cornerRadius = CornerRadius(cell * 0.12f)
                )

                when (tile) {
                    TileType.WALL -> drawWallBlock(tx, ty, cell, palette.wallTop, palette.wallSide)
                    TileType.CRACK_BLOCK -> drawCrackBlock(tx, ty, cell)
                    TileType.SWITCH -> drawSwitchTile(tx, ty, cell, snapshot.switchOn, snapshot.tickTimeSec)
                    TileType.GATE_CORAL -> drawGateTile(tx, ty, cell, closed = !snapshot.switchOn, color = CoralPop)
                    TileType.GATE_MINT -> drawGateTile(tx, ty, cell, closed = snapshot.switchOn, color = AquaMint)
                    TileType.MIRROR_SLASH -> drawMirrorTile(tx, ty, cell, slash = true)
                    TileType.MIRROR_BACKSLASH -> drawMirrorTile(tx, ty, cell, slash = false)
                    TileType.TELEPORT_A -> drawTeleportRing(tx, ty, cell, BerryViolet, snapshot.tickTimeSec)
                    TileType.TELEPORT_B -> drawTeleportRing(tx, ty, cell, SkyPulse, snapshot.tickTimeSec + 1.5f)
                    TileType.PLATE -> drawPressurePlate(tx, ty, cell, pressed = snapshot.crates.contains(GridPos(x, y)))
                    TileType.SPIKE_PULSE -> drawSpikeTile(tx, ty, cell, snapshot.spikesArmed, snapshot.spikesWarning, snapshot.tickTimeSec)
                    TileType.PORTAL -> drawPortal(tx, ty, cell, snapshot.portalUnlocked, snapshot.tickTimeSec)
                    TileType.FLOOR -> Unit
                }
            }
        }

        // 2. Pushable Sun Crates
        for (crate in snapshot.crates) {
            drawSunCrate(
                originX + crate.x * cell,
                originY + crate.y * cell,
                cell,
                onPlate = snapshot.plates.contains(crate)
            )
        }

        // 3. Star Gems
        for (gem in snapshot.gems) {
            drawStarGem(
                originX + (gem.x + 0.5f) * cell,
                originY + (gem.y + 0.5f) * cell,
                cell,
                snapshot.tickTimeSec + gem.x * 0.7f + gem.y * 0.5f
            )
        }

        // 4. Dash Trail
        for (pt in snapshot.trail) {
            val alpha = pt.life.coerceIn(0f, 1f) * 0.45f
            drawCircle(
                color = SunGold.copy(alpha = alpha),
                radius = cell * 0.24f * pt.life.coerceIn(0.2f, 1f),
                center = Offset(originX + pt.x * cell, originY + pt.y * cell)
            )
        }

        // 5. Shockwave rings
        for (sw in snapshot.shockwaves) {
            drawCircle(
                color = Color(sw.colorArgb).copy(alpha = (sw.life / 0.4f).coerceIn(0f, 1f) * 0.7f),
                radius = sw.radius * cell,
                center = Offset(originX + sw.x * cell, originY + sw.y * cell),
                style = Stroke(width = cell * 0.08f)
            )
        }

        // 6. Live Patrol Bugs
        for (bug in snapshot.bugs) {
            drawPatrolBug(originX, originY, cell, bug, snapshot.tickTimeSec)
        }

        // 7. Spark Mascot (Player)
        drawSparkPlayer(
            cx = originX + (snapshot.playerVisualX + 0.5f) * cell,
            cy = originY + (snapshot.playerVisualY + 0.5f) * cell,
            cell = cell,
            facing = snapshot.playerFacing,
            squashX = snapshot.squashX,
            squashY = snapshot.squashY,
            time = snapshot.tickTimeSec
        )

        // 8. In-game Hint Arrow (pulses directly from player!)
        val hint = snapshot.hintDirection
        if (hint != null) {
            drawHintArrow(
                cx = originX + (snapshot.playerVisualX + 0.5f) * cell,
                cy = originY + (snapshot.playerVisualY + 0.5f) * cell,
                cell = cell,
                dir = hint,
                time = snapshot.tickTimeSec
            )
        }

        // 9. Particles
        for (p in snapshot.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val center = Offset(originX + p.x * cell, originY + p.y * cell)
            val r = p.radius * cell * (0.4f + 0.6f * alpha)
            if (p.isStar) {
                drawStarShape(center, r * 1.4f, r * 0.6f, Color(p.colorArgb).copy(alpha = alpha))
            } else {
                drawCircle(Color(p.colorArgb).copy(alpha = alpha), radius = r, center = center)
            }
        }

        // 10. Floating Score Popups
        for (pop in snapshot.popups) {
            val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            val c = Color(pop.colorArgb)
            popupPaint.color = android.graphics.Color.argb(
                (alpha * 255).toInt(),
                (c.red * 255).toInt(),
                (c.green * 255).toInt(),
                (c.blue * 255).toInt()
            )
            popupPaint.textSize = (cell * 0.34f).coerceAtLeast(24f)
            drawContext.canvas.nativeCanvas.drawText(
                pop.text,
                originX + pop.x * cell,
                originY + pop.y * cell,
                popupPaint
            )
        }
    }
}

private fun DrawScope.drawWallBlock(x: Float, y: Float, cell: Float, top: Color, side: Color) {
    val inset = cell * 0.04f
    val r = cell * 0.22f
    // 3D lower extrusion
    drawRoundRect(
        color = side,
        topLeft = Offset(x + inset, y + inset + cell * 0.08f),
        size = Size(cell - inset * 2f, cell - inset * 2f - cell * 0.04f),
        cornerRadius = CornerRadius(r)
    )
    // Glossy top face
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(top.copy(alpha = 1f), top.copy(alpha = 0.85f)),
            startY = y,
            endY = y + cell
        ),
        topLeft = Offset(x + inset, y + inset),
        size = Size(cell - inset * 2f, cell - inset * 2f - cell * 0.14f),
        cornerRadius = CornerRadius(r)
    )
    // Specular highlight bar
    drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(x + cell * 0.18f, y + cell * 0.14f),
        size = Size(cell * 0.64f, cell * 0.14f),
        cornerRadius = CornerRadius(cell * 0.07f)
    )
}

private fun DrawScope.drawCrackBlock(x: Float, y: Float, cell: Float) {
    val inset = cell * 0.07f
    drawRoundRect(
        color = Color(0xFF92400E),
        topLeft = Offset(x + inset, y + inset + cell * 0.06f),
        size = Size(cell - inset * 2f, cell - inset * 2f),
        cornerRadius = CornerRadius(cell * 0.2f)
    )
    drawRoundRect(
        color = Color(0xFFF59E0B),
        topLeft = Offset(x + inset, y + inset),
        size = Size(cell - inset * 2f, cell - inset * 2f - cell * 0.1f),
        cornerRadius = CornerRadius(cell * 0.2f)
    )
    // Crack zigzag lines
    val p = Path().apply {
        moveTo(x + cell * 0.22f, y + cell * 0.24f)
        lineTo(x + cell * 0.48f, y + cell * 0.46f)
        lineTo(x + cell * 0.36f, y + cell * 0.64f)
        lineTo(x + cell * 0.68f, y + cell * 0.78f)
        moveTo(x + cell * 0.48f, y + cell * 0.46f)
        lineTo(x + cell * 0.76f, y + cell * 0.32f)
    }
    drawPath(p, Color(0xFF78350F), style = Stroke(width = cell * 0.06f, cap = StrokeCap.Round))
}

private fun DrawScope.drawSwitchTile(x: Float, y: Float, cell: Float, isOn: Boolean, time: Float) {
    val cx = x + cell * 0.5f
    val cy = y + cell * 0.5f
    val pulse = 1f + sin(time * 5f) * 0.08f
    val r = cell * 0.3f * pulse
    val color = if (isOn) AquaMint else CoralPop
    drawCircle(color.copy(alpha = 0.26f), radius = cell * 0.42f, center = Offset(cx, cy))
    val diamond = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r, cy)
        close()
    }
    drawPath(diamond, color)
    drawPath(diamond, Color.White.copy(alpha = 0.7f), style = Stroke(width = cell * 0.045f))
}

private fun DrawScope.drawGateTile(x: Float, y: Float, cell: Float, closed: Boolean, color: Color) {
    val inset = cell * 0.08f
    if (closed) {
        drawRoundRect(
            color = color.copy(alpha = 0.35f),
            topLeft = Offset(x + inset, y + inset),
            size = Size(cell - inset * 2f, cell - inset * 2f),
            cornerRadius = CornerRadius(cell * 0.18f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(x + inset, y + inset),
            size = Size(cell - inset * 2f, cell - inset * 2f),
            cornerRadius = CornerRadius(cell * 0.18f),
            style = Stroke(width = cell * 0.09f)
        )
        // Cross bars
        drawLine(color, Offset(x + cell * 0.28f, y + cell * 0.28f), Offset(x + cell * 0.72f, y + cell * 0.72f), cell * 0.08f, StrokeCap.Round)
        drawLine(color, Offset(x + cell * 0.72f, y + cell * 0.28f), Offset(x + cell * 0.28f, y + cell * 0.72f), cell * 0.08f, StrokeCap.Round)
    } else {
        drawRoundRect(
            color = color.copy(alpha = 0.38f),
            topLeft = Offset(x + inset, y + inset),
            size = Size(cell - inset * 2f, cell - inset * 2f),
            cornerRadius = CornerRadius(cell * 0.18f),
            style = Stroke(width = cell * 0.045f)
        )
    }
}

private fun DrawScope.drawMirrorTile(x: Float, y: Float, cell: Float, slash: Boolean) {
    val start = if (slash) Offset(x + cell * 0.2f, y + cell * 0.8f) else Offset(x + cell * 0.2f, y + cell * 0.2f)
    val end = if (slash) Offset(x + cell * 0.8f, y + cell * 0.2f) else Offset(x + cell * 0.8f, y + cell * 0.8f)
    // Glow backing
    drawLine(AquaMint.copy(alpha = 0.35f), start, end, cell * 0.28f, StrokeCap.Round)
    drawLine(Color(0xFF0E7490), start, end, cell * 0.18f, StrokeCap.Round)
    drawLine(Color.White, start, end, cell * 0.08f, StrokeCap.Round)
}

private fun DrawScope.drawTeleportRing(x: Float, y: Float, cell: Float, color: Color, time: Float) {
    val cx = x + cell * 0.5f
    val cy = y + cell * 0.5f
    drawCircle(color.copy(alpha = 0.25f), cell * 0.42f, Offset(cx, cy))
    rotate(degrees = (time * 90f) % 360f, pivot = Offset(cx, cy)) {
        drawCircle(
            color = color,
            radius = cell * 0.31f,
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.09f)
        )
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(cx - cell * 0.31f, cy - cell * 0.31f),
            size = Size(cell * 0.62f, cell * 0.62f),
            style = Stroke(width = cell * 0.055f, cap = StrokeCap.Round)
        )
    }
    drawCircle(Color.White.copy(alpha = 0.85f), cell * 0.11f, Offset(cx, cy))
}

private fun DrawScope.drawPressurePlate(x: Float, y: Float, cell: Float, pressed: Boolean) {
    val inset = cell * 0.14f
    val c = if (pressed) AquaMint else SunGold
    drawRoundRect(
        color = c.copy(alpha = 0.22f),
        topLeft = Offset(x + inset, y + inset),
        size = Size(cell - inset * 2f, cell - inset * 2f),
        cornerRadius = CornerRadius(cell * 0.16f)
    )
    drawRoundRect(
        color = c,
        topLeft = Offset(x + inset, y + inset),
        size = Size(cell - inset * 2f, cell - inset * 2f),
        cornerRadius = CornerRadius(cell * 0.16f),
        style = Stroke(width = cell * 0.06f)
    )
    drawStarShape(Offset(x + cell * 0.5f, y + cell * 0.5f), cell * 0.2f, cell * 0.09f, c.copy(alpha = 0.85f))
}

private fun DrawScope.drawSunCrate(x: Float, y: Float, cell: Float, onPlate: Boolean) {
    val inset = cell * 0.09f
    val top = if (onPlate) AquaMint else SunGold
    val side = if (onPlate) Color(0xFF047857) else Color(0xFFB45309)
    drawRoundRect(
        color = side,
        topLeft = Offset(x + inset, y + inset + cell * 0.07f),
        size = Size(cell - inset * 2f, cell - inset * 2f),
        cornerRadius = CornerRadius(cell * 0.18f)
    )
    drawRoundRect(
        color = top,
        topLeft = Offset(x + inset, y + inset),
        size = Size(cell - inset * 2f, cell - inset * 2f - cell * 0.08f),
        cornerRadius = CornerRadius(cell * 0.18f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f),
        radius = cell * 0.15f,
        center = Offset(x + cell * 0.5f, y + cell * 0.46f)
    )
}

private fun DrawScope.drawSpikeTile(
    x: Float,
    y: Float,
    cell: Float,
    armed: Boolean,
    warning: Boolean,
    time: Float
) {
    val cx = x + cell * 0.5f
    val cy = y + cell * 0.5f
    val baseColor = when {
        armed -> CoralPop.copy(alpha = 0.35f)
        warning -> SunGold.copy(alpha = 0.25f + sin(time * 22f) * 0.12f)
        else -> Color.Black.copy(alpha = 0.22f)
    }
    drawRoundRect(
        color = baseColor,
        topLeft = Offset(x + cell * 0.1f, y + cell * 0.1f),
        size = Size(cell * 0.8f, cell * 0.8f),
        cornerRadius = CornerRadius(cell * 0.15f)
    )
    val offsets = listOf(
        Offset(cx - cell * 0.18f, cy - cell * 0.16f),
        Offset(cx + cell * 0.18f, cy - cell * 0.16f),
        Offset(cx - cell * 0.18f, cy + cell * 0.18f),
        Offset(cx + cell * 0.18f, cy + cell * 0.18f)
    )
    offsets.forEach { o ->
        if (armed) {
            val h = cell * 0.22f
            val p = Path().apply {
                moveTo(o.x, o.y - h)
                lineTo(o.x + cell * 0.11f, o.y + cell * 0.08f)
                lineTo(o.x - cell * 0.11f, o.y + cell * 0.08f)
                close()
            }
            drawPath(p, CoralPop)
            drawPath(p, Color.White.copy(alpha = 0.65f), style = Stroke(width = cell * 0.025f))
        } else {
            drawCircle(
                color = if (warning) SunGold else Color.White.copy(alpha = 0.28f),
                radius = cell * (if (warning) 0.085f else 0.06f),
                center = o
            )
        }
    }
}

private fun DrawScope.drawPortal(x: Float, y: Float, cell: Float, unlocked: Boolean, time: Float) {
    val cx = x + cell * 0.5f
    val cy = y + cell * 0.5f
    if (unlocked) {
        val pulse = 1f + sin(time * 6f) * 0.1f
        drawCircle(SunGold.copy(alpha = 0.35f), cell * 0.46f * pulse, Offset(cx, cy))
        rotate(degrees = (time * 120f) % 360f, pivot = Offset(cx, cy)) {
            drawCircle(
                brush = Brush.sweepGradient(listOf(SunGold, AquaMint, CoralPop, SunGold)),
                radius = cell * 0.36f,
                center = Offset(cx, cy),
                style = Stroke(width = cell * 0.1f)
            )
        }
        drawCircle(Color.White, cell * 0.16f * pulse, Offset(cx, cy))
    } else {
        drawCircle(Color.White.copy(alpha = 0.12f), cell * 0.34f, Offset(cx, cy))
        drawCircle(
            color = Color.White.copy(alpha = 0.4f),
            radius = cell * 0.34f,
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.06f)
        )
        // Small lock dot
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(cx - cell * 0.1f, cy - cell * 0.04f),
            size = Size(cell * 0.2f, cell * 0.16f),
            cornerRadius = CornerRadius(cell * 0.04f)
        )
    }
}

private fun DrawScope.drawStarGem(cx: Float, cy: Float, cell: Float, phase: Float) {
    val bob = sin(phase * 3.8f) * cell * 0.06f
    val scale = 1f + sin(phase * 5.2f) * 0.08f
    drawCircle(SunGold.copy(alpha = 0.28f), cell * 0.34f * scale, Offset(cx, cy + bob))
    rotate(degrees = sin(phase * 2.2f) * 14f, pivot = Offset(cx, cy + bob)) {
        drawStarShape(Offset(cx, cy + bob), cell * 0.3f * scale, cell * 0.14f * scale, SunGold)
        drawStarShape(Offset(cx, cy + bob), cell * 0.16f * scale, cell * 0.075f * scale, Color.White.copy(alpha = 0.85f))
    }
}

private fun DrawScope.drawPatrolBug(
    originX: Float,
    originY: Float,
    cell: Float,
    bug: ActiveBug,
    time: Float
) {
    val cx = originX + (bug.x + 0.5f) * cell
    val cy = originY + (bug.y + 0.5f) * cell
    val bob = abs(sin(time * 9f)) * cell * 0.06f
    val r = cell * 0.31f

    // Shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.3f),
        topLeft = Offset(cx - r * 0.9f, cy + r * 0.55f),
        size = Size(r * 1.8f, r * 0.5f)
    )
    // Shell body
    drawCircle(CoralPop, radius = r, center = Offset(cx, cy - bob))
    drawCircle(Color(0xFF9F1239), radius = r, center = Offset(cx, cy - bob), style = Stroke(width = cell * 0.055f))
    // Expressive eyes facing movement direction
    val eyeShift = bug.facingX * r * 0.22f
    drawCircle(Color.White, r * 0.24f, Offset(cx + eyeShift - r * 0.24f, cy - bob - r * 0.1f))
    drawCircle(Color.White, r * 0.24f, Offset(cx + eyeShift + r * 0.24f, cy - bob - r * 0.1f))
    drawCircle(Color(0xFF1E1B4B), r * 0.12f, Offset(cx + eyeShift - r * 0.2f, cy - bob - r * 0.08f))
    drawCircle(Color(0xFF1E1B4B), r * 0.12f, Offset(cx + eyeShift + r * 0.28f, cy - bob - r * 0.08f))
    // Tiny horn/antenna
    drawLine(SunGold, Offset(cx - r * 0.25f, cy - bob - r * 0.8f), Offset(cx - r * 0.45f, cy - bob - r * 1.15f), cell * 0.045f, StrokeCap.Round)
    drawLine(SunGold, Offset(cx + r * 0.25f, cy - bob - r * 0.8f), Offset(cx + r * 0.45f, cy - bob - r * 1.15f), cell * 0.045f, StrokeCap.Round)
}

private fun DrawScope.drawSparkPlayer(
    cx: Float,
    cy: Float,
    cell: Float,
    facing: Direction,
    squashX: Float,
    squashY: Float,
    time: Float
) {
    val idleBob = sin(time * 4.5f) * cell * 0.03f
    val rx = cell * 0.36f * squashX
    val ry = cell * 0.36f * squashY
    val py = cy + idleBob

    // Glow aura
    drawCircle(SunGold.copy(alpha = 0.28f), cell * 0.48f, Offset(cx, py))
    // Shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(cx - cell * 0.28f, cy + cell * 0.26f),
        size = Size(cell * 0.56f, cell * 0.16f)
    )
    // Cute rounded Spark body
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF3A0), SunGold, Color(0xFFF59E0B)),
            center = Offset(cx - rx * 0.2f, py - ry * 0.25f),
            radius = maxOf(rx, ry) * 1.4f
        ),
        topLeft = Offset(cx - rx, py - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    // Teal goggles band
    drawRoundRect(
        color = AquaMint,
        topLeft = Offset(cx - rx * 0.78f, py - ry * 0.62f),
        size = Size(rx * 1.56f, ry * 0.44f),
        cornerRadius = CornerRadius(cell * 0.12f)
    )
    val ex = facing.dx * cell * 0.08f
    val ey = facing.dy * cell * 0.05f
    val blinking = (time % 3.6f) > 3.45f
    if (blinking) {
        drawLine(Color(0xFF1E1B4B), Offset(cx + ex - cell * 0.16f, py + ey - cell * 0.02f), Offset(cx + ex - cell * 0.06f, py + ey - cell * 0.02f), cell * 0.05f, StrokeCap.Round)
        drawLine(Color(0xFF1E1B4B), Offset(cx + ex + cell * 0.06f, py + ey - cell * 0.02f), Offset(cx + ex + cell * 0.16f, py + ey - cell * 0.02f), cell * 0.05f, StrokeCap.Round)
    } else {
        drawCircle(Color(0xFF1E1B4B), cell * 0.065f, Offset(cx + ex - cell * 0.11f, py + ey + cell * 0.02f))
        drawCircle(Color(0xFF1E1B4B), cell * 0.065f, Offset(cx + ex + cell * 0.11f, py + ey + cell * 0.02f))
        drawCircle(Color.White, cell * 0.025f, Offset(cx + ex - cell * 0.125f, py + ey))
        drawCircle(Color.White, cell * 0.025f, Offset(cx + ex + cell * 0.095f, py + ey))
    }
    // Rosy cheeks + smile
    drawCircle(CoralPop.copy(alpha = 0.55f), cell * 0.055f, Offset(cx - cell * 0.19f, py + cell * 0.1f))
    drawCircle(CoralPop.copy(alpha = 0.55f), cell * 0.055f, Offset(cx + cell * 0.19f, py + cell * 0.1f))
    drawArc(
        color = Color(0xFF1E1B4B),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx + ex - cell * 0.08f, py + ey + cell * 0.05f),
        size = Size(cell * 0.16f, cell * 0.1f),
        style = Stroke(width = cell * 0.04f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawHintArrow(
    cx: Float,
    cy: Float,
    cell: Float,
    dir: Direction,
    time: Float
) {
    val pulse = sin(time * 9f) * cell * 0.12f
    val dist = cell * 0.62f + pulse
    val tipX = cx + dir.dx * (dist + cell * 0.25f)
    val tipY = cy + dir.dy * (dist + cell * 0.25f)
    val baseX = cx + dir.dx * (dist - cell * 0.08f)
    val baseY = cy + dir.dy * (dist - cell * 0.08f)
    val perpX = -dir.dy * cell * 0.2f
    val perpY = dir.dx * cell * 0.2f
    val arrow = Path().apply {
        moveTo(tipX, tipY)
        lineTo(baseX + perpX, baseY + perpY)
        lineTo(baseX - perpX, baseY - perpY)
        close()
    }
    drawPath(arrow, AquaMint)
    drawPath(arrow, Color.White, style = Stroke(width = cell * 0.04f))
}

private fun DrawScope.drawStarShape(center: Offset, outerR: Float, innerR: Float, color: Color) {
    val path = Path()
    for (i in 0 until 10) {
        val angle = -PI / 2.0 + i * PI / 5.0
        val r = if (i % 2 == 0) outerR else innerR
        val px = center.x + (cos(angle) * r).toFloat()
        val py = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path, color)
}
