package peakride.android.input

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import peakride.core.input.InputDeviceDescriptor

data class InputAxisDescriptor(val axis: Int, val min: Float, val max: Float, val flat: Float, val fuzz: Float, val source: Int)
data class DetailedInputDevice(val descriptor: InputDeviceDescriptor, val axes: List<InputAxisDescriptor>, val keyboardType: Int, val descriptorString: String)

/**
 * Reports physically attached Android input devices only. This does not inject touch,
 * translate input into another app, or imply that a game accepts remapped controls.
 */
class AndroidInputDeviceRepository(context: Context) {
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager

    fun connectedDevices(): List<InputDeviceDescriptor> =
        InputDevice.getDeviceIds().toList().mapNotNull { id ->
            val device = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (device.isVirtual) return@mapNotNull null
            val sources = device.sources
            InputDeviceDescriptor(
                id = device.id,
                name = device.name,
                vendorId = device.vendorId,
                productId = device.productId,
                isKeyboard = device.keyboardType != InputDevice.KEYBOARD_TYPE_NONE ||
                    (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD,
                isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE,
                isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK,
                sources = sources
            )
        }

    /** Axis ranges are reported per physical device; mappings must not assume a standard layout. */
    fun detailedDevices(): List<DetailedInputDevice> = connectedDevices().mapNotNull { descriptor ->
        val device = InputDevice.getDevice(descriptor.id) ?: return@mapNotNull null
        DetailedInputDevice(
            descriptor = descriptor,
            axes = device.motionRanges.map { range ->
                InputAxisDescriptor(range.axis, range.min, range.max, range.flat, range.fuzz, range.source)
            },
            keyboardType = device.keyboardType,
            descriptorString = device.descriptor
        )
    }

    fun registerListener(listener: InputManager.InputDeviceListener) {
        inputManager.registerInputDeviceListener(listener, null)
    }

    fun unregisterListener(listener: InputManager.InputDeviceListener) {
        inputManager.unregisterInputDeviceListener(listener)
    }
}
