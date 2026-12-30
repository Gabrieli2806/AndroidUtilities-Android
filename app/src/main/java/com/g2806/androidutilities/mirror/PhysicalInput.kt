package com.g2806.androidutilities.mirror

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.g2806.androidutilities.core.HidKeyboard
import com.g2806.androidutilities.core.HidMouse
import com.g2806.androidutilities.core.PadState
import com.g2806.androidutilities.core.Uhid
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The keyboard, mouse and gamepad connected to this phone, passed to the other one as if they were plugged into it. The
 * keyboard and the gamepad go over as soon as they are here: the other phone needs a moment to open a new one, and what
 * is pressed meanwhile is lost. Main thread only.
 */
class PhysicalInput(private val send: (ByteArray) -> Unit) {
    private val keyboard = HidKeyboard()
    private val mouse = HidMouse()
    private var pad = PadState()
    private var hasKeyboard = false
    private var hasMouse = false
    private var hasPad = false
    private var restX = 0f
    private var restY = 0f
    private var altAlone = false

    /** Left Alt alone was pressed: the mouse goes back to this phone. */
    var onLeave: () -> Unit = {}

    /** Plugs in over there what is connected here, and unplugs what no longer is. */
    fun update() {
        val devices = InputDevice.getDeviceIds().toList().mapNotNull(InputDevice::getDevice).filter { !it.isVirtual }
        val keyboards = devices.any { it.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && it.isExternalOrFull() }
        val pads = devices.any { it.isPad() }
        if (keyboards && !hasKeyboard) { hasKeyboard = true; send(Uhid.createKeyboard()) }
        if (!keyboards && hasKeyboard) { hasKeyboard = false; keyboard.releaseAll(); send(Uhid.destroy(Uhid.KEYBOARD)) }
        if (pads && !hasPad) { hasPad = true; send(Uhid.createGamepad()); send(pad.toMessage()) }
        if (!pads && hasPad) { hasPad = false; pad = PadState(); send(Uhid.destroy(Uhid.GAMEPAD)) }
    }

    /** Whether it was a key of a real keyboard or gamepad, and was sent. */
    fun key(e: KeyEvent): Boolean {
        val down = when (e.action) { KeyEvent.ACTION_DOWN -> true; KeyEvent.ACTION_UP -> false; else -> return false }
        val device = e.device ?: return false
        if (device.isVirtual) return false
        if (device.isPad() && padKey(e.keyCode, down)) return true
        if (device.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC) return false
        val usage = HidKeyboard.usage(e.scanCode)
        if (usage == 0) return false
        if (usage == LEFT_ALT) { if (down) altAlone = e.repeatCount == 0 || altAlone else if (altAlone) { altAlone = false; onLeave() } }
        else if (down) altAlone = false
        if (!hasKeyboard) { hasKeyboard = true; send(Uhid.createKeyboard()) }
        keyboard.key(usage, down)?.let(send)
        return true
    }

    private fun padKey(keyCode: Int, down: Boolean): Boolean {
        val bit = BUTTONS[keyCode]
        val next = when {
            bit != null -> pad.copy(buttons = if (down) pad.buttons or bit else pad.buttons and bit.inv())
            keyCode == KeyEvent.KEYCODE_BUTTON_L2 -> pad.copy(leftTrigger = if (down) maxOf(pad.leftTrigger, 1f) else 0f)
            keyCode == KeyEvent.KEYCODE_BUTTON_R2 -> pad.copy(rightTrigger = if (down) maxOf(pad.rightTrigger, 1f) else 0f)
            keyCode == KeyEvent.KEYCODE_DPAD_UP -> pad.copy(up = down)
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> pad.copy(down = down)
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> pad.copy(left = down)
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> pad.copy(right = down)
            else -> return false
        }
        pad(next)
        return true
    }

    /** Whether it was a gamepad's sticks and triggers, and was sent. */
    fun sticks(e: MotionEvent): Boolean {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.actionMasked != MotionEvent.ACTION_MOVE) return false
        fun axis(a: Int) = e.getAxisValue(a).let { v -> if (abs(v) < (e.device?.getMotionRange(a, e.source)?.flat ?: 0f)) 0f else v }
        val hatX = e.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = e.getAxisValue(MotionEvent.AXIS_HAT_Y)
        pad(
            pad.copy(
                leftX = axis(MotionEvent.AXIS_X), leftY = axis(MotionEvent.AXIS_Y), rightX = axis(MotionEvent.AXIS_Z), rightY = axis(MotionEvent.AXIS_RZ),
                leftTrigger = maxOf(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE)),
                rightTrigger = maxOf(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)),
                left = hatX < -0.5f, right = hatX > 0.5f, up = hatY < -0.5f, down = hatY > 0.5f,
            ),
        )
        return true
    }

    private fun pad(next: PadState) {
        if (next == pad && hasPad) return
        pad = next
        if (!hasPad) { hasPad = true; send(Uhid.createGamepad()) }
        send(next.toMessage())
    }

    /** Plugs the mouse in, before it moves. */
    fun mouseCame() { if (!hasMouse) { hasMouse = true; send(Uhid.createMouse()) } }

    /** A captured mouse: it only says how much it moved. */
    fun mouse(e: MotionEvent): Boolean {
        mouseCame()
        // Moves come in batches; the parts of a pixel are kept for the next one.
        for (i in 0 until e.historySize) { restX += e.getHistoricalX(i); restY += e.getHistoricalY(i) }
        restX += e.x
        restY += e.y
        val dx = restX.toInt()
        val dy = restY.toInt()
        restX -= dx
        restY -= dy
        mouse.buttons(e.buttonState)?.let(send)
        mouse.move(dx, dy).forEach(send)
        if (e.actionMasked == MotionEvent.ACTION_SCROLL)
            send(mouse.wheel(e.getAxisValue(MotionEvent.AXIS_VSCROLL).roundToInt(), e.getAxisValue(MotionEvent.AXIS_HSCROLL).roundToInt()))
        altAlone = false
        return true
    }

    /** Unplugs the mouse, so that its arrow goes from the other screen. */
    fun mouseLeft() {
        if (!hasMouse) return
        hasMouse = false
        mouse.buttons(0)?.let(send)
        send(Uhid.destroy(Uhid.MOUSE))
    }

    /** This view no longer hears the keys: nothing stays pressed over there. */
    fun releaseAll() {
        if (hasKeyboard) send(keyboard.releaseAll())
        if (hasPad) pad(PadState())
    }

    /** Some phones call their side buttons a full keyboard; those have no letters. */
    private fun InputDevice.isExternalOrFull() = hasKeys(KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_SPACE).all { it }

    private fun InputDevice.isPad() = supportsSource(InputDevice.SOURCE_GAMEPAD) || supportsSource(InputDevice.SOURCE_JOYSTICK)

    private companion object {
        const val LEFT_ALT = 0xE2
        val BUTTONS = mapOf(
            KeyEvent.KEYCODE_BUTTON_A to PadState.A, KeyEvent.KEYCODE_BUTTON_B to PadState.B, KeyEvent.KEYCODE_BUTTON_X to PadState.X, KeyEvent.KEYCODE_BUTTON_Y to PadState.Y,
            KeyEvent.KEYCODE_BUTTON_L1 to PadState.L1, KeyEvent.KEYCODE_BUTTON_R1 to PadState.R1, KeyEvent.KEYCODE_BUTTON_SELECT to PadState.SELECT,
            KeyEvent.KEYCODE_BUTTON_START to PadState.START, KeyEvent.KEYCODE_BUTTON_MODE to PadState.MODE, KeyEvent.KEYCODE_BUTTON_THUMBL to PadState.L3,
            KeyEvent.KEYCODE_BUTTON_THUMBR to PadState.R3,
        )
    }
}
