package com.alex.calmblocks.input

import android.view.MotionEvent

/**
 * Digital state of a pad's analog inputs: hat axes (D-pad as axis), both sticks with
 * hysteresis (press 0.5, release 0.35) and analog triggers read as buttons.
 */
internal class AxisInput {
    var hatLeft = false; private set
    var hatRight = false; private set
    var hatUp = false; private set
    var hatDown = false; private set
    /** Stick directions: left stick left/right/up/down, then right stick left/right/up/down (see [KeyBindings.STICK_CODES]). */
    val stick = BooleanArray(8)
    var leftTrigger = false; private set
    var rightTrigger = false; private set

    val anyActive: Boolean
        get() = hatLeft || hatRight || hatUp || hatDown || stick.any { it } ||
            leftTrigger || rightTrigger

    fun update(e: MotionEvent) {
        val hx = e.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y)
        hatLeft = past(hatLeft, -hx)
        hatRight = past(hatRight, hx)
        hatUp = past(hatUp, -hy)
        hatDown = past(hatDown, hy)

        val lx = e.getAxisValue(MotionEvent.AXIS_X)
        val ly = e.getAxisValue(MotionEvent.AXIS_Y)
        // Right stick: RX/RY when the device has an RX range and analog triggers on LTRIGGER/BRAKE (the usual layout
        // with Z/RZ then being something else); otherwise Z/RZ.
        val dev = e.device
        val rxRy = dev != null && dev.getMotionRange(MotionEvent.AXIS_RX) != null &&
            (dev.getMotionRange(MotionEvent.AXIS_LTRIGGER) != null || dev.getMotionRange(MotionEvent.AXIS_BRAKE) != null)
        val rx = e.getAxisValue(if (rxRy) MotionEvent.AXIS_RX else MotionEvent.AXIS_Z)
        val ry = e.getAxisValue(if (rxRy) MotionEvent.AXIS_RY else MotionEvent.AXIS_RZ)
        stick[0] = past(stick[0], -lx)
        stick[1] = past(stick[1], lx)
        stick[2] = past(stick[2], -ly)
        stick[3] = past(stick[3], ly)
        stick[4] = past(stick[4], -rx)
        stick[5] = past(stick[5], rx)
        stick[6] = past(stick[6], -ry)
        stick[7] = past(stick[7], ry)

        val lt = maxOf(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE))
        val rt = maxOf(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS))
        leftTrigger = past(leftTrigger, lt)
        rightTrigger = past(rightTrigger, rt)
    }

    fun clear() {
        hatLeft = false; hatRight = false; hatUp = false; hatDown = false
        stick.fill(false)
        leftTrigger = false; rightTrigger = false
    }

    /** Value `v` measured in the direction of interest: engages above 0.5, releases below 0.35. */
    private fun past(wasActive: Boolean, v: Float): Boolean =
        if (wasActive) v > RELEASE else v > PRESS

    private companion object {
        const val PRESS = 0.5f
        const val RELEASE = 0.35f
    }
}
