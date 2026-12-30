package com.g2806.androidutilities.mirror

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Rect
import android.hardware.input.InputManager
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import com.g2806.androidutilities.core.Composer
import com.g2806.androidutilities.core.ControlMessages
import com.g2806.androidutilities.core.Keys
import com.g2806.androidutilities.core.TypedText

/** The other device's screen: shows its video, and sends it every finger and what this phone's keyboard writes. */
@SuppressLint("ViewConstructor")
class MirrorView(context: Context, private val session: MirrorSession) : SurfaceView(context), SurfaceHolder.Callback {
    private var videoWidth = 0
    private var videoHeight = 0
    private val composer = Composer()
    private val physical = PhysicalInput(session::send)

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        holder.addCallback(this)
        physical.onLeave = ::releasePointerCapture
        // For a keyboard or gamepad that is already connected; it does not open the on-screen one.
        post { requestFocus() }
    }

    /** The mouse connected to this phone moves only on the other one, as games want it. Left Alt gives it back. */
    fun captureMouse() {
        requestFocus()
        // Android only gives it to the window with the focus, which the menu that asks for it still has.
        if (hasWindowFocus()) requestPointerCapture() else wantsMouse = true
    }

    private var wantsMouse = false

    override fun onCapturedPointerEvent(event: MotionEvent) = physical.mouse(event)

    override fun onPointerCaptureChange(hasCapture: Boolean) {
        super.onPointerCaptureChange(hasCapture)
        if (hasCapture) physical.mouseCame() else physical.mouseLeft()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) physical.releaseAll()
        else if (wantsMouse) {
            wantsMouse = false
            post { requestFocus(); requestPointerCapture() }
        }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (physical.sticks(event)) return true
        if (event.actionMasked == MotionEvent.ACTION_SCROLL && videoWidth > 0) {
            val x = (event.x * videoWidth / width).toInt().coerceIn(0, videoWidth - 1)
            val y = (event.y * videoHeight / height).toInt().coerceIn(0, videoHeight - 1)
            session.send(ControlMessages.scroll(x, y, videoWidth, videoHeight, event.getAxisValue(MotionEvent.AXIS_HSCROLL), event.getAxisValue(MotionEvent.AXIS_VSCROLL)))
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    fun setVideoSize(width: Int, height: Int) {
        videoWidth = width
        videoHeight = height
    }

    fun showKeyboard() {
        requestFocus()
        context.getSystemService(InputMethodManager::class.java).showSoftInput(this, 0)
    }

    override fun surfaceCreated(holder: SurfaceHolder) = session.setSurface(holder.surface)
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
    override fun surfaceDestroyed(holder: SurfaceHolder) = session.setSurface(null)

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // A swipe from the edge is the other device's Back, not this phone's.
        if (android.os.Build.VERSION.SDK_INT >= 29) systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (videoWidth == 0 || width == 0) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> touch(Keys.ACTION_DOWN, e, e.actionIndex)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> touch(Keys.ACTION_UP, e, e.actionIndex)
            MotionEvent.ACTION_CANCEL -> for (i in 0 until e.pointerCount) touch(Keys.ACTION_UP, e, i)
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) touch(Keys.ACTION_MOVE, e, i)
        }
        return true
    }

    private fun touch(action: Int, e: MotionEvent, i: Int) {
        val x = (e.getX(i) * videoWidth / width).toInt().coerceIn(0, videoWidth - 1)
        val y = (e.getY(i) * videoHeight / height).toInt().coerceIn(0, videoHeight - 1)
        session.send(ControlMessages.touch(action, e.getPointerId(i).toLong(), x, y, videoWidth, videoHeight, if (action == Keys.ACTION_UP) 0f else 1f))
    }

    // ---- This phone's keyboard

    override fun onCheckIsTextEditor() = true

    /** Before the on-screen keyboard, which keeps some keys of a real one (a Shift let go, a gamepad's buttons) for itself. */
    override fun onKeyPreIme(keyCode: Int, event: KeyEvent) = physicalKey(event) || super.onKeyPreIme(keyCode, event)

    private fun physicalKey(event: KeyEvent): Boolean {
        // Ctrl+V pastes what was copied here: it is put there just before the key arrives.
        if (event.keyCode == KeyEvent.KEYCODE_V && event.isCtrlPressed && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0)
            myClipboard()?.let { session.send(ControlMessages.setClipboard(0, it, paste = false)) }
        return physical.key(event)
    }

    private val devices = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = physical.update()
        override fun onInputDeviceRemoved(deviceId: Int) = physical.update()
        override fun onInputDeviceChanged(deviceId: Int) = physical.update()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        context.getSystemService(InputManager::class.java).registerInputDeviceListener(devices, null)
        physical.update()
    }

    override fun onDetachedFromWindow() {
        context.getSystemService(InputManager::class.java).unregisterInputDeviceListener(devices)
        super.onDetachedFromWindow()
    }

    override fun onCreateInputConnection(info: EditorInfo): InputConnection {
        // No suggestions: the words belong to a field this phone does not see.
        info.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        info.imeOptions = EditorInfo.IME_ACTION_NONE or EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        composer.finish()
        return object : BaseInputConnection(this, false) {
            override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean { put(composer.commit(text.toString())); return true }
            override fun setComposingText(text: CharSequence, newCursorPosition: Int): Boolean { put(composer.compose(text.toString())); return true }
            override fun finishComposingText(): Boolean { composer.finish(); return true }
            override fun deleteSurroundingText(before: Int, after: Int): Boolean { composer.finish(); delete(before); return true }
            override fun deleteSurroundingTextInCodePoints(before: Int, after: Int) = deleteSurroundingText(before, after)
            override fun performEditorAction(actionCode: Int): Boolean { session.send(ControlMessages.press(Keys.ENTER)); return true }
            override fun sendKeyEvent(event: KeyEvent): Boolean = key(event)
        }
    }

    private fun put(edit: Composer.Edit) {
        delete(edit.delete)
        TypedText.messages(edit.insert).forEach(session::send)
    }

    private fun delete(count: Int) = repeat(count.coerceAtMost(100)) { session.send(ControlMessages.press(Keys.DEL)) }

    override fun onKeyDown(keyCode: Int, event: KeyEvent) = key(event) || super.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: KeyEvent) = key(event) || super.onKeyUp(keyCode, event)

    /** A key of a physical keyboard or of the on-screen one; this phone keeps its own system keys. */
    private fun key(event: KeyEvent): Boolean {
        if (event.isSystem || event.action !in 0..1) return false
        session.send(ControlMessages.keycode(event.action, event.keyCode, event.repeatCount, event.metaState))
        return true
    }

    /** The text copied on this phone, or null. */
    fun myClipboard(): String? = context.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotEmpty() }
}
