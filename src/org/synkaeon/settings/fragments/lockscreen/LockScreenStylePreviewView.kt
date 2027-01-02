/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import com.android.internal.graphics.ColorUtils
import com.android.settings.R
import org.synkaeon.settings.utils.NewStylePart
import org.synkaeon.settings.utils.SystemStyle

/**
 * The lock screen and the page for the PIN in the style that is set, beside each other. All numbers
 * are dp of a screen of 393 x 873, as in LockScreenLook and BouncerLook of SystemUI.
 */
class LockScreenStylePreviewView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    /** The places of a style. [lockY] is null where no lock can be seen. */
    private class Look(
        val lockY: Float?,
        val shortcutX: Float,
        val shortcutY: Float,
        val shortcutSize: Float,
        val shortcutFill: Int,
        val cardTop: Float,
        val cardSide: Float,
        val cardCorner: Float,
        val pin: Pin,
    )

    private class Pin(
        val hasLock: Boolean = false,
        val messageY: Float,
        val dotsY: Float,
        val keysTop: Float,
        val keySize: Float,
        val columnStep: Float,
        val rowStep: Float,
        val keyFill: Int,
        val digitSize: Float,
        /** Of the emergency call, from the left and from the top. */
        val callX: Float,
        val callY: Float,
        val hasCallFill: Boolean,
        val deleteX: Float,
        val deleteY: Float,
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }
    private val backdrop = Paint()
    private val colors = wallpaperColors()
    private val lock: Drawable? = context.getDrawable(R.drawable.ic_lock_closed)?.mutate()
    private val flashlight: Drawable? = context.getDrawable(R.drawable.ic_flashlight)?.mutate()
    private val camera: Drawable? = context.getDrawable(R.drawable.ic_settings_camera)?.mutate()
    private val emergency = context.getString(R.string.lockscreen_style_preview_emergency)
    private val clip = Path()
    private val box = RectF()
    private var look = STOCK

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = readStyle()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun wallpaperColors(): IntArray {
        val manager = WallpaperManager.getInstance(context)
        val colors =
            manager?.getWallpaperColors(WallpaperManager.FLAG_LOCK)
                ?: manager?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        val primary = colors?.primaryColor?.toArgb() ?: FALLBACK_COLOR
        val secondary = colors?.secondaryColor?.toArgb() ?: primary
        // White is drawn on it, whatever the wallpaper is.
        return intArrayOf(
            ColorUtils.blendARGB(primary, Color.BLACK, .3f),
            ColorUtils.blendARGB(secondary, Color.BLACK, .5f),
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        for (key in listOf(NewStylePart.LOCK_SCREEN.setting, SystemStyle.SETTING)) {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(key), false, observer, UserHandle.USER_ALL)
        }
        readStyle()
    }

    override fun onDetachedFromWindow() {
        context.contentResolver.unregisterContentObserver(observer)
        super.onDetachedFromWindow()
    }

    private fun readStyle() {
        val read = { key: String ->
            Settings.Secure.getStringForUser(
                context.contentResolver, key, UserHandle.USER_CURRENT)
        }
        val own = read(NewStylePart.LOCK_SCREEN.setting) ?: NewStylePart.FOLLOW
        val value = if (own == NewStylePart.FOLLOW) read(SystemStyle.SETTING) else own
        look =
            when (SystemStyle.of(value)) {
                SystemStyle.COLOR_OS -> COLOR_OS
                SystemStyle.ONE_UI -> ONE_UI
                SystemStyle.HYPER_OS -> HYPER_OS
                SystemStyle.STOCK -> STOCK
            }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        backdrop.shader =
            LinearGradient(0f, 0f, 0f, SCREEN_HEIGHT, colors[0], colors[1], Shader.TileMode.CLAMP)
        box.set(0f, 0f, SCREEN_WIDTH, SCREEN_HEIGHT)
        clip.rewind()
        clip.addRoundRect(box, SCREEN_CORNER, SCREEN_CORNER, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(height / SCREEN_HEIGHT, width / (2 * SCREEN_WIDTH + GAP))
        val start = (width - (2 * SCREEN_WIDTH + GAP) * scale) / 2
        // The lock screen comes first, also from right to left.
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        for (index in 0..1) {
            val place = if (isRtl) 1 - index else index
            canvas.save()
            canvas.translate(start + place * (SCREEN_WIDTH + GAP) * scale, 0f)
            canvas.scale(scale, scale)
            canvas.clipPath(clip)
            canvas.drawPaint(backdrop)
            if (index == 0) drawLockScreen(canvas) else drawPin(canvas)
            canvas.restore()
        }
    }

    private fun drawLockScreen(canvas: Canvas) {
        look.lockY?.let { draw(canvas, lock, SCREEN_WIDTH / 2, it, LOCK_SIZE) }
        text.typeface = Typeface.create(Typeface.DEFAULT, 500, false)
        drawText(canvas, CLOCK, SCREEN_WIDTH / 2, 190f, 84f)
        for (card in 0..1) {
            val top = look.cardTop + card * (CARD_HEIGHT + CARD_GAP)
            box.set(look.cardSide, top, SCREEN_WIDTH - look.cardSide, top + CARD_HEIGHT)
            fill(canvas, CARD_FILL, look.cardCorner)
            paint.color = LINE_FILL
            canvas.drawCircle(box.left + 36f, box.centerY(), 20f, paint)
            box.set(box.left + 72f, box.centerY() - 16f, box.left + 190f, box.centerY() - 6f)
            fill(canvas, LINE_FILL, 5f)
            box.set(box.left, box.top + 22f, box.left + 220f, box.top + 32f)
            fill(canvas, LINE_FILL, 5f)
        }
        val y = SCREEN_HEIGHT - look.shortcutY
        val end = SCREEN_WIDTH - look.shortcutX
        for ((icon, x) in listOf(flashlight to look.shortcutX, camera to end)) {
            paint.color = look.shortcutFill
            canvas.drawCircle(x, y, look.shortcutSize / 2, paint)
            draw(canvas, icon, x, y, 24f)
        }
    }

    private fun drawPin(canvas: Canvas) {
        canvas.drawColor(PIN_DIM)
        val pin = look.pin
        if (pin.hasLock) draw(canvas, lock, SCREEN_WIDTH / 2, 56f, LOCK_SIZE)
        val middle = SCREEN_WIDTH / 2
        box.set(middle - 70f, pin.messageY - 7f, middle + 70f, pin.messageY + 7f)
        fill(canvas, MESSAGE_FILL, 7f)
        for (dot in 0..3) {
            paint.color = if (dot < 2) Color.WHITE else EMPTY_DOT
            canvas.drawCircle(SCREEN_WIDTH / 2 + (dot - 1.5f) * 24f, pin.dotsY, 6f, paint)
        }
        text.typeface = Typeface.create(Typeface.DEFAULT, 400, false)
        for (key in 1..10) {
            val column = if (key == 10) 1 else (key - 1) % 3
            val x = SCREEN_WIDTH / 2 + (column - 1) * pin.columnStep
            val y = pin.keysTop + pin.keySize / 2 + (key - 1) / 3 * pin.rowStep
            paint.color = pin.keyFill
            canvas.drawCircle(x, y, pin.keySize / 2, paint)
            drawText(canvas, (key % 10).toString(), x, y, pin.digitSize)
        }
        box.set(pin.deleteX - 14f, pin.deleteY - 4f, pin.deleteX + 14f, pin.deleteY + 4f)
        fill(canvas, MESSAGE_FILL, 4f)
        if (pin.hasCallFill) {
            text.textSize = CALL_SIZE
            val half = text.measureText(emergency) / 2 + 14f
            box.set(pin.callX - half, pin.callY - 14f, pin.callX + half, pin.callY + 14f)
            fill(canvas, CARD_FILL, 14f)
        }
        drawText(canvas, emergency, pin.callX, pin.callY, CALL_SIZE)
    }

    private fun fill(canvas: Canvas, color: Int, corner: Float) {
        paint.color = color
        canvas.drawRoundRect(box, corner, corner, paint)
    }

    private fun drawText(canvas: Canvas, string: String, x: Float, y: Float, size: Float) {
        text.textSize = size
        canvas.drawText(string, x, y - (text.ascent() + text.descent()) / 2, text)
    }

    private fun draw(canvas: Canvas, icon: Drawable?, x: Float, y: Float, size: Float) {
        icon ?: return
        canvas.save()
        canvas.translate(x - size / 2, y - size / 2)
        // The bounds are whole numbers, the screen is drawn small.
        canvas.scale(size / ICON_PIXELS, size / ICON_PIXELS)
        icon.setTint(Color.WHITE)
        icon.setBounds(0, 0, ICON_PIXELS, ICON_PIXELS)
        icon.draw(canvas)
        canvas.restore()
    }

    private companion object {
        const val SCREEN_WIDTH = 393f
        const val SCREEN_HEIGHT = 873f
        const val SCREEN_CORNER = 44f
        const val GAP = 40f
        const val CLOCK = "9:41"
        const val LOCK_SIZE = 24f
        const val CALL_SIZE = 15f
        const val CARD_HEIGHT = 76f
        const val CARD_GAP = 9f
        const val ICON_PIXELS = 96
        const val CARD_FILL = 0x40FFFFFF
        const val LINE_FILL = 0x80FFFFFF.toInt()
        const val MESSAGE_FILL = 0xCCFFFFFF.toInt()
        const val EMPTY_DOT = 0x4DFFFFFF
        const val PIN_DIM = 0x66000000
        const val FALLBACK_COLOR = 0xFF5B6B8C.toInt()

        val STOCK =
            Look(
                lockY = 763f,
                shortcutX = 40f,
                shortcutY = 56f,
                shortcutSize = 48f,
                shortcutFill = 0x66000000,
                cardTop = 290f,
                cardSide = 16f,
                cardCorner = 28f,
                pin =
                    Pin(
                        messageY = 110f,
                        dotsY = 260f,
                        keysTop = 360f,
                        keySize = 84f,
                        columnStep = 108f,
                        rowStep = 96f,
                        keyFill = 0x33FFFFFF,
                        digitSize = 32f,
                        callX = SCREEN_WIDTH / 2,
                        callY = 790f,
                        hasCallFill = true,
                        deleteX = SCREEN_WIDTH / 2 - 108f,
                        deleteY = 690f,
                    ),
            )

        val COLOR_OS =
            Look(
                lockY = 52f,
                shortcutX = 50f,
                shortcutY = 62f,
                shortcutSize = 48f,
                shortcutFill = 0x4D808080,
                cardTop = 290f,
                cardSide = 16f,
                cardCorner = 24f,
                pin =
                    Pin(
                        messageY = 180f,
                        dotsY = 250f,
                        keysTop = 326f,
                        keySize = 68f,
                        columnStep = 90f,
                        rowStep = 86f,
                        keyFill = 0x33FFFFFF,
                        digitSize = 30f,
                        callX = SCREEN_WIDTH / 2,
                        callY = 793f,
                        hasCallFill = true,
                        deleteX = SCREEN_WIDTH / 2 + 90f,
                        deleteY = 618f,
                    ),
            )

        val ONE_UI =
            Look(
                lockY = 56f,
                shortcutX = 49f,
                shortcutY = 56f,
                shortcutSize = 50f,
                shortcutFill = 0x7AFFFFFF,
                cardTop = 290f,
                cardSide = 16f,
                cardCorner = 26f,
                pin =
                    Pin(
                        hasLock = true,
                        messageY = 395f,
                        dotsY = 447f,
                        keysTop = 479f,
                        keySize = 60f,
                        columnStep = 88f,
                        rowStep = 74f,
                        keyFill = 0x33FFFFFF,
                        digitSize = 26f,
                        callX = SCREEN_WIDTH / 2,
                        callY = 807f,
                        hasCallFill = false,
                        deleteX = SCREEN_WIDTH / 2 - 88f,
                        deleteY = 731f,
                    ),
            )

        val HYPER_OS =
            Look(
                lockY = null,
                shortcutX = 54.5f,
                shortcutY = 54.5f,
                shortcutSize = 48f,
                shortcutFill = Color.TRANSPARENT,
                cardTop = 620f,
                cardSide = 14f,
                cardCorner = 22f,
                pin =
                    Pin(
                        messageY = 118f,
                        dotsY = 455f,
                        keysTop = 519f,
                        keySize = 62f,
                        columnStep = 124f,
                        rowStep = 62f,
                        keyFill = Color.TRANSPARENT,
                        digitSize = 31f,
                        callX = SCREEN_WIDTH / 2 - 103f,
                        callY = 791f,
                        hasCallFill = false,
                        deleteX = SCREEN_WIDTH / 2 + 103f,
                        deleteY = 791f,
                    ),
            )
    }
}
