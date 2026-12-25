package com.example.feature.controller

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ConnectedController(
    val deviceId: Int,
    val name: String,
    val descriptor: String,
    val isGamepad: Boolean
)

data class ControllerTelemetryState(
    val controllers: List<ConnectedController> = emptyList(),
    val pressedButtons: Set<String> = emptySet(),
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    val lastEventSummary: String = "Press any button or move sticks on a connected gamepad."
)

class ControllerViewModel(context: Context) : ViewModel() {
    private val inputManager: InputManager? =
        context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val _state = MutableStateFlow(ControllerTelemetryState())
    val state: StateFlow<ControllerTelemetryState> = _state.asStateFlow()

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            refreshDevices("Controller connected.")
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            refreshDevices("Controller disconnected.")
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            refreshDevices()
        }
    }

    init {
        refreshDevices()
        runCatching { inputManager?.registerInputDeviceListener(deviceListener, null) }
    }

    fun refreshDevices(notice: String? = null) {
        val list = runCatching {
            InputDevice.getDeviceIds()
                .toList()
                .mapNotNull { id -> InputDevice.getDevice(id) }
        }.getOrDefault(emptyList())
            .filter { device ->
                val sources = device.sources
                val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                val isJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                (isGamepad || isJoystick) && !device.isVirtual
            }
            .map { device ->
                ConnectedController(
                    deviceId = device.id,
                    name = device.name ?: "Android Gamepad",
                    descriptor = device.descriptor ?: "HID-${device.id}",
                    isGamepad = (device.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                )
            }
        _state.update { current ->
            current.copy(
                controllers = list,
                lastEventSummary = notice ?: current.lastEventSummary
            )
        }
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        val label = mapKeyLabel(event.keyCode) ?: return false
        _state.update { current ->
            val updatedButtons = if (event.action == KeyEvent.ACTION_DOWN) {
                current.pressedButtons + label
            } else if (event.action == KeyEvent.ACTION_UP) {
                current.pressedButtons - label
            } else {
                current.pressedButtons
            }
            current.copy(
                pressedButtons = updatedButtons,
                lastEventSummary = "$label ${if (event.action == KeyEvent.ACTION_DOWN) "pressed" else "released"}"
            )
        }
        return false
    }

    fun onMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK) {
            return false
        }
        val lx = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_X))
        val ly = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Y))
        val rx = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_Z))
        val ry = applyDeadzone(event.getAxisValue(MotionEvent.AXIS_RZ))
        val lt = event.getAxisValue(MotionEvent.AXIS_LTRIGGER).coerceIn(0f, 1f)
            .takeIf { it > 0.01f } ?: event.getAxisValue(MotionEvent.AXIS_BRAKE).coerceIn(0f, 1f)
        val rt = event.getAxisValue(MotionEvent.AXIS_RTRIGGER).coerceIn(0f, 1f)
            .takeIf { it > 0.01f } ?: event.getAxisValue(MotionEvent.AXIS_GAS).coerceIn(0f, 1f)

        _state.update {
            it.copy(
                leftStickX = lx,
                leftStickY = ly,
                rightStickX = rx,
                rightStickY = ry,
                leftTrigger = lt,
                rightTrigger = rt,
                lastEventSummary = "Axis update • L(${"%.2f".format(lx)}, ${"%.2f".format(ly)}) R(${"%.2f".format(rx)}, ${"%.2f".format(ry)})"
            )
        }
        return false
    }

    private fun applyDeadzone(v: Float): Float = if (kotlin.math.abs(v) < 0.06f) 0f else v.coerceIn(-1f, 1f)

    private fun mapKeyLabel(keyCode: Int): String? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> "A / Cross"
        KeyEvent.KEYCODE_BUTTON_B -> "B / Circle"
        KeyEvent.KEYCODE_BUTTON_X -> "X / Square"
        KeyEvent.KEYCODE_BUTTON_Y -> "Y / Triangle"
        KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
        KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
        KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
        KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
        KeyEvent.KEYCODE_BUTTON_START -> "Start"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
        KeyEvent.KEYCODE_DPAD_UP -> "D-Up"
        KeyEvent.KEYCODE_DPAD_DOWN -> "D-Down"
        KeyEvent.KEYCODE_DPAD_LEFT -> "D-Left"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "D-Right"
        else -> null
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { inputManager?.unregisterInputDeviceListener(deviceListener) }
    }
}
