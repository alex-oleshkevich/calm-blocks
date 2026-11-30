package com.alex.calmblocks.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ControllerInfo(
    val name: String,
    val descriptor: String,
    val deviceId: Int,
)

/** Tracks the connected game controller through [InputManager.InputDeviceListener] (no restart needed). */
class ControllerMonitor(context: Context) {
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val _connected = MutableStateFlow<ControllerInfo?>(null)
    val connected: StateFlow<ControllerInfo?> = _connected.asStateFlow()

    /** Called on the main thread when the controller in use is removed. */
    var onDisconnected: (() -> Unit)? = null

    private var started = false

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) {
            val current = _connected.value
            refresh()
            if (current != null && current.deviceId == deviceId) onDisconnected?.invoke()
        }
    }

    fun start() {
        if (started) return
        started = true
        inputManager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        inputManager.unregisterInputDeviceListener(listener)
    }

    private fun refresh() {
        val devices = InputDevice.getDeviceIds().toList().mapNotNull { id -> InputDevice.getDevice(id) }.filter { d -> isController(d) }
        val current = _connected.value
        val pick = devices.firstOrNull { it.id == current?.deviceId } ?: devices.firstOrNull()
        val next = pick?.let { ControllerInfo(it.name, it.descriptor, it.id) }
        if (next != current) _connected.value = next
    }

    private fun isController(d: InputDevice): Boolean {
        if (d.isVirtual) return false
        val s = d.sources
        return s and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            s and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
    }
}
