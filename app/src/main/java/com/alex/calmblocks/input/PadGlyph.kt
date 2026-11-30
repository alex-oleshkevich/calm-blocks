package com.alex.calmblocks.input

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.alex.calmblocks.data.OkButton

/** Controller buttons by physical position; glyphs are generic, no brand marks. */
enum class PadButton { SOUTH, EAST, WEST, NORTH, L1, R1, START, SELECT, DPAD_UP, DPAD_DOWN, DPAD_LEFT, DPAD_RIGHT, DPAD_LR }

fun menuBackButton(ok: OkButton): PadButton = if (ok == OkButton.BOTTOM) PadButton.EAST else PadButton.SOUTH

/**
 * Face buttons: 4-dot diamond with the pressed position filled in [accent]. D-pad: cross with the arm filled.
 * L1/R1/Start/Select: a pill (1.6x wider than [size]) with a letter or symbol.
 */
@Composable
fun PadGlyph(button: PadButton, size: Dp, color: Color, accent: Color) {
    val measurer = rememberTextMeasurer()
    val pill = button == PadButton.L1 || button == PadButton.R1 ||
        button == PadButton.START || button == PadButton.SELECT
    val modifier = if (pill) Modifier.size(width = size * 1.6f, height = size * 0.7f) else Modifier.size(size)
    Canvas(modifier) {
        val dim = color.copy(alpha = 0.35f)
        when (button) {
            PadButton.SOUTH, PadButton.EAST, PadButton.WEST, PadButton.NORTH -> faceDiamond(button, dim, accent)
            PadButton.DPAD_UP, PadButton.DPAD_DOWN, PadButton.DPAD_LEFT, PadButton.DPAD_RIGHT, PadButton.DPAD_LR ->
                dpadCross(button, dim, accent)
            else -> {
                val r = this.size.height / 2f
                drawRoundRect(color, Offset.Zero, this.size, CornerRadius(r, r), style = Stroke(width = this.size.height * 0.08f))
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                when (button) {
                    PadButton.L1, PadButton.R1 -> {
                        val style = TextStyle(color = color, fontSize = (this.size.height * 0.5f).toSp(), fontWeight = FontWeight.Medium)
                        val layout = measurer.measure(if (button == PadButton.L1) "L" else "R", style)
                        drawText(layout, topLeft = Offset(c.x - layout.size.width / 2f, c.y - layout.size.height / 2f))
                    }
                    PadButton.START -> {
                        val s = this.size.height * 0.22f
                        val p = Path().apply {
                            moveTo(c.x - s * 0.7f, c.y - s)
                            lineTo(c.x + s * 1.1f, c.y)
                            lineTo(c.x - s * 0.7f, c.y + s)
                            close()
                        }
                        drawPath(p, color)
                    }
                    else -> { // SELECT: two bars
                        val w = this.size.height * 0.5f
                        val h = this.size.height * 0.08f
                        val gap = this.size.height * 0.1f
                        drawRoundRect(color, Offset(c.x - w / 2f, c.y - gap - h / 2f), Size(w, h), CornerRadius(h / 2f))
                        drawRoundRect(color, Offset(c.x - w / 2f, c.y + gap - h / 2f), Size(w, h), CornerRadius(h / 2f))
                    }
                }
            }
        }
    }
}

private fun DrawScope.faceDiamond(pressed: PadButton, dim: Color, accent: Color) {
    val s = size.minDimension
    val c = Offset(size.width / 2f, size.height / 2f)
    val off = s * 0.34f
    val r = s * 0.14f
    fun dot(b: PadButton, dx: Float, dy: Float) =
        drawCircle(if (b == pressed) accent else dim, r, Offset(c.x + dx, c.y + dy))
    dot(PadButton.NORTH, 0f, -off)
    dot(PadButton.SOUTH, 0f, off)
    dot(PadButton.WEST, -off, 0f)
    dot(PadButton.EAST, off, 0f)
}

private fun DrawScope.dpadCross(button: PadButton, dim: Color, accent: Color) {
    val s = size.minDimension
    val arm = s * 0.32f
    val len = s * 0.36f
    val c = Offset(size.width / 2f, size.height / 2f)
    val rad = CornerRadius(s * 0.06f)
    fun arm(b: Boolean, topLeft: Offset, sz: Size) = drawRoundRect(if (b) accent else dim, topLeft, sz, rad)
    val up = button == PadButton.DPAD_UP
    val down = button == PadButton.DPAD_DOWN
    val left = button == PadButton.DPAD_LEFT || button == PadButton.DPAD_LR
    val right = button == PadButton.DPAD_RIGHT || button == PadButton.DPAD_LR
    arm(up, Offset(c.x - arm / 2f, c.y - arm / 2f - len), Size(arm, len + arm / 2f))
    arm(down, Offset(c.x - arm / 2f, c.y), Size(arm, len + arm / 2f))
    arm(left, Offset(c.x - arm / 2f - len, c.y - arm / 2f), Size(len + arm / 2f, arm))
    arm(right, Offset(c.x, c.y - arm / 2f), Size(len + arm / 2f, arm))
}
