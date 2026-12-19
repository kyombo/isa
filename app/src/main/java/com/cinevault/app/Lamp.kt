package com.cinevault.app

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Colours for the sign-in lamp. */
object LampPalette {
    val presets = listOf(
        Color(245, 166, 35),
        Color(34, 211, 238),
        Color(34, 197, 94),
        Color(232, 232, 236),
        Color(236, 72, 153)
    )

    /** Dark text on a light colour, white text on a dark colour. */
    fun textOn(c: Color): Color {
        val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (lum > 0.5f) Color(18, 18, 22) else Color.White
    }

    fun mix(a: Color, b: Color, t: Float): Color = lerp(a, b, t.coerceIn(0f, 1f))

    fun same(a: Color, b: Color): Boolean =
        (a.red * 255).toInt() == (b.red * 255).toInt() &&
            (a.green * 255).toInt() == (b.green * 255).toInt() &&
            (a.blue * 255).toInt() == (b.blue * 255).toInt()
}

/** The movement of the lamp: the pull-string swings like a pendulum and can be dragged. */
class LampModel {
    var lightOn = true
    var glow = 1f
    var ringAng = 0f
    var ringVel = 2.8f            // a little push so it is swinging when the screen opens
    var ringLen = 0f
    var lenVel = 0f
    var dragging = false
    var moved = false
    var startX = 0f
    var startY = 0f
    var lastMoveT = 0.0
    var lastT = -1.0
    var firstT = -1.0
    var clock = 0.0

    var k = 1f
    var radius = 50f
    val shadeAng = (57.0 * PI / 180.0).toFloat()
    var base = Offset.Zero
    var knee = Offset.Zero
    var tip = Offset.Zero
    var origin = Offset.Zero      // centre of the shade opening
    var anchor = Offset.Zero      // where the string hangs from
    var ring = Offset.Zero
    var restLen = 70f

    /** A point of the shade (its own coordinates) -> the screen. */
    fun w(lx: Float, ly: Float): Offset {
        val c = cos(shadeAng)
        val s = sin(shadeAng)
        return Offset(origin.x + lx * c - ly * s, origin.y + lx * s + ly * c)
    }

    fun layout(width: Float, height: Float) {
        k = min(height / 400f, width / 440f)
        val cx = width * 0.30f
        val by = height - 87f * k
        base = Offset(cx, by)
        knee = Offset(cx - 40f * k, by - 123f * k)
        tip = Offset(cx - 12f * k, by - 233f * k)
        radius = 62f * k
        origin = Offset(tip.x + 0.95f * radius * sin(shadeAng), tip.y - 0.95f * radius * cos(shadeAng))
        anchor = w(0f, radius * 0.95f)
        restLen = 92f * k
        if (ringLen <= 0f) ringLen = restLen
        ring = Offset(anchor.x + ringLen * sin(ringAng), anchor.y + ringLen * cos(ringAng))
    }

    fun step(t: Double, width: Float, height: Float) {
        layout(width, height)
        if (lastT < 0) {
            lastT = t
            firstT = t
        }
        val dt = min(0.05, t - lastT).toFloat()
        lastT = t
        clock = t - firstT

        if (!dragging && dt > 0f) {
            val steps = 2
            val h = dt / steps
            for (i in 0 until steps) {
                val sway = 0.3f * sin(t.toFloat() * 1.1f)
                val angAcc = -24f * (restLen / max(ringLen, 20f)) * sin(ringAng) - 0.7f * ringVel + sway
                ringVel += angAcc * h
                ringAng += ringVel * h
                val lenAcc = -180f * (ringLen - restLen) - 9f * lenVel
                lenVel += lenAcc * h
                ringLen += lenVel * h
            }
        }
        val target = if (lightOn) 1f else 0f
        glow += (target - glow) * min(1f, dt * 9f)
        ring = Offset(anchor.x + ringLen * sin(ringAng), anchor.y + ringLen * cos(ringAng))
    }

    private fun now(): Double = System.nanoTime() / 1_000_000_000.0

    fun touchDown(x: Float, y: Float, grab: Float) {
        if (hypot(x - ring.x, y - ring.y) < grab) {
            dragging = true
            moved = false
            startX = x
            startY = y
            lastMoveT = now()
            ringVel = 0f
            lenVel = 0f
        }
    }

    fun touchMove(x: Float, y: Float) {
        if (!dragging) return
        if (hypot(x - startX, y - startY) > 10f) moved = true
        val dx = x - anchor.x
        val dy = y - anchor.y
        val ang = atan2(dx, dy).coerceIn(-1.45f, 1.45f)
        val d = hypot(dx, dy)
        val t = now()
        val dtm = max(0.008, t - lastMoveT).toFloat()
        lastMoveT = t
        ringVel = 0.6f * ringVel + 0.4f * (ang - ringAng) / dtm
        ringAng = ang
        ringLen = min(max(d, restLen * 0.5f), restLen * 1.8f)
        lenVel = 0f
    }

    /** Returns true when the light was switched. */
    fun touchUp(): Boolean {
        if (!dragging) return false
        dragging = false
        var toggled = false
        if (ringLen > restLen + 22f * k || !moved) {
            lightOn = !lightOn
            toggled = true
        }
        ringVel = (ringVel * 0.7f).coerceIn(-14f, 14f)
        return toggled
    }
}

/** The lamp picture. Pull the ring (drag it down and let go) to switch the light. */
@Composable
fun LampScene(accent: Color, modifier: Modifier = Modifier) {
    val model = remember { LampModel() }
    var frame by remember { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current
    val dens = LocalDensity.current.density
    val paint = remember { Paint().apply { isAntiAlias = true } }

    LaunchedEffect(Unit) {
        while (true) {
            androidx.compose.runtime.withFrameNanos { frame = it }
        }
    }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                model.touchDown(down.position.x, down.position.y, 30f * dens)
                if (model.dragging) {
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        model.touchMove(change.position.x, change.position.y)
                        change.consume()
                    }
                    if (model.touchUp()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            }
        }
    ) {
        val t = frame / 1_000_000_000.0       // reading the frame here redraws the picture every frame
        model.step(t, size.width, size.height)
        drawLamp(model, accent, paint, dens)
    }
}

private fun poly(pts: List<Offset>): Path {
    val p = Path()
    if (pts.isEmpty()) return p
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) {
        p.lineTo(pts[i].x, pts[i].y)
    }
    p.close()
    return p
}

private fun DrawScope.joint(accent: Color, p: Offset, r: Float) {
    drawCircle(color = accent, radius = r, center = p)
    drawCircle(color = LampPalette.mix(accent, Color.Black, 0.45f), radius = r, center = p, style = Stroke(width = 1.5f))
}

private fun DrawScope.drawLamp(m: LampModel, accent: Color, paint: Paint, dens: Float) {
    val k = m.k
    val glow = m.glow

    // background
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(17, 15, 12), Theme.bg)),
        topLeft = Offset.Zero,
        size = size
    )

    if (glow > 0.01f) {
        // soft light around the shade
        val r1 = 420f * k
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.25f * glow), accent.copy(alpha = 0f)),
                center = m.origin, radius = r1
            ),
            radius = r1, center = m.origin
        )
        val r2 = 130f * k
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.42f * glow), accent.copy(alpha = 0f)),
                center = m.origin, radius = r2
            ),
            radius = r2, center = m.origin
        )

        // the beam of light
        val len = 700f * k
        val cone = poly(
            listOf(
                m.w(0f, -m.radius),
                m.w(len, -m.radius - 0.27f * len),
                m.w(len, m.radius + 0.19f * len),
                m.w(0f, m.radius)
            )
        )
        drawPath(
            path = cone,
            brush = Brush.linearGradient(
                colors = listOf(accent.copy(alpha = 0.55f * glow), accent.copy(alpha = 0f)),
                start = m.origin, end = m.w(len, 0f)
            )
        )
    }

    // foot
    drawOval(
        color = Color(22, 22, 26),
        topLeft = Offset(m.base.x - 48f * k, m.base.y - 4f * k),
        size = Size(96f * k, 18f * k)
    )

    // arms
    val arm = Path()
    arm.moveTo(m.base.x, m.base.y)
    arm.lineTo(m.knee.x, m.knee.y)
    arm.lineTo(m.tip.x, m.tip.y)
    drawPath(arm, Color(52, 52, 60), style = Stroke(width = 11f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(arm, Color(19, 19, 23), style = Stroke(width = 8f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // shade
    val d = m.radius * 0.86f
    val dome = ArrayList<Offset>()
    for (i in 0..36) {
        val th = ((90.0 + 180.0 * i / 36.0) * PI / 180.0).toFloat()
        dome.add(m.w(d * cos(th), m.radius * sin(th)))
    }
    val domePath = poly(dome)
    drawPath(
        path = domePath,
        brush = Brush.linearGradient(
            colors = listOf(Color(92, 94, 102), Color(26, 27, 31)),
            start = m.w(-d, -m.radius), end = m.w(0f, m.radius)
        )
    )
    if (glow > 0.02f) {
        drawPath(domePath, accent.copy(alpha = 0.19f * glow))
    }
    val opening = ArrayList<Offset>()
    for (i in 0 until 36) {
        val th = (2.0 * PI * i / 36.0).toFloat()
        opening.add(m.w(8f * k * cos(th), m.radius * sin(th)))
    }
    val lit = LampPalette.mix(accent, Color.White, 0.6f)
    drawPath(poly(opening), LampPalette.mix(Color(46, 47, 52), lit, glow))

    // joints
    joint(accent, m.base, 7f * k)
    joint(accent, m.knee, 7f * k)
    joint(accent, m.w(-m.radius * 0.86f * 0.96f, m.radius * 0.16f), 6.5f * k)

    // the pull-string and its ring
    drawLine(Color(178, 178, 186), m.anchor, m.ring, strokeWidth = 1.5f)
    val rr = (if (m.dragging) 9f else 8f) * max(k, 1f)
    drawCircle(color = accent, radius = rr, center = m.ring)
    drawCircle(color = Color(20, 20, 24), radius = rr * 0.42f, center = m.ring)

    // hint next to the ring
    if (m.dragging || m.clock < 8.0) {
        val text = if (m.lightOn) "Pull to turn off" else "Pull to turn on"
        paint.textSize = 11f * dens
        paint.color = android.graphics.Color.rgb(230, 230, 235)
        val tw = paint.measureText(text)
        val fm = paint.fontMetrics
        val th = fm.descent - fm.ascent
        val pad = 8f * dens
        val boxLeft = m.ring.x + 16f * max(k, 1f)
        val boxTop = m.ring.y - (th + pad) / 2f
        val boxSize = Size(tw + pad * 2f, th + pad)
        drawRoundRect(Color(26, 28, 32), Offset(boxLeft, boxTop), boxSize, CornerRadius(4f * dens, 4f * dens))
        drawRoundRect(Color(77, 77, 85), Offset(boxLeft, boxTop), boxSize, CornerRadius(4f * dens, 4f * dens), style = Stroke(width = 1f))
        drawContext.canvas.nativeCanvas.drawText(text, boxLeft + pad, boxTop + pad / 2f - fm.ascent, paint)
    }
}
