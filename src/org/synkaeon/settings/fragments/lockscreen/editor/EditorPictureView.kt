/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import com.android.settings.R
import kotlin.math.max
import org.synkaeon.settings.fragments.lockscreen.ClockUtils
import org.synkaeon.settings.fragments.lockscreen.LockScreenClockView
import org.synkaeon.settings.fragments.lockscreen.SystemLockScreenView
import org.synkaeon.settings.utils.SubjectCover

/**
 * The lock screen of the editor. The wallpaper is the lowest surface, the lock screen of SystemUI
 * lies over it, and both are below the window. So the subject of the wallpaper, which is in the
 * window, stands in front of the clock. It takes no touches.
 *
 * While SystemUI gives no picture, a clock that this app draws stands in.
 */
class EditorPictureView(context: Context) : FrameLayout(context) {
    private val wallpaper = SurfaceView(context)
    private val lockScreen = SystemLockScreenView(context, null)
    private val subject = ImageView(context)
    private val standIn = FrameLayout(context)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var bitmap: Bitmap? = null
    private var clockStyle = -1
    private val measureCover = Runnable { onClockCovered?.invoke(clockCover()) }

    /** Hears which part of the clock is behind the subject, from 0 to 1. */
    var onClockCovered: ((Float) -> Unit)? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val radius = resources.getDimension(R.dimen.phone_preview_shell_corner_radius)
        wallpaper.setCornerRadius(radius)
        wallpaper.holder.addCallback(
            object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) {}

                override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) =
                    drawWallpaper()

                override fun surfaceDestroyed(holder: SurfaceHolder) {}
            })
        lockScreen.showBelowWindow()
        lockScreen.setCornerRadius(radius)
        lockScreen.onShownChanged = { standIn.visibility = if (it) INVISIBLE else VISIBLE }
        subject.scaleType = ImageView.ScaleType.CENTER_CROP
        subject.clipToOutline = true
        subject.outlineProvider =
            object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        for (view in listOf(wallpaper, lockScreen, standIn, subject)) {
            addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
    }

    fun showPicture(picture: EditorPicture?) {
        if (picture?.wallpaper !== bitmap) {
            bitmap = picture?.wallpaper
            drawWallpaper()
        }
        subject.setImageBitmap(picture?.subject)
        measureCoverSoon()
    }

    /** The subject with this opacity, or hidden with null. */
    fun showSubject(opacity: Float?) {
        subject.visibility = if (opacity == null) GONE else VISIBLE
        subject.alpha = opacity ?: 1f
    }

    /** The clock takes some frames until it is laid out. */
    private fun measureCoverSoon() {
        removeCallbacks(measureCover)
        postDelayed(measureCover, MEASURE_DELAY_MS)
    }

    /** The stand-in has the place and size of the real clock, also while it is not to be seen. */
    private fun clockCover(): Float {
        val clock = standIn.getChildAt(0) ?: return 0f
        if (width < SMALLER || height < SMALLER || subject.drawable == null) return 0f
        return try {
            SubjectCover.ofClock(alphasOf(clock), alphasOf(subject))
        } catch (e: RuntimeException) {
            // A clock that only the GPU can draw
            Log.w(TAG, "Cannot measure the clock", e)
            0f
        }
    }

    private fun alphasOf(view: View): IntArray {
        val small =
            Bitmap.createBitmap(width / SMALLER, height / SMALLER, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(small).apply { scale(1f / SMALLER, 1f / SMALLER) })
        return SubjectCover.alphas(small).also { small.recycle() }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(measureCover)
        super.onDetachedFromWindow()
    }

    fun showLockScreen(
        values: Map<String, String>,
        extras: SystemLockScreenView.Extras,
        newClockStyle: Int,
    ) {
        if (newClockStyle != clockStyle) {
            clockStyle = newClockStyle
            standIn.removeAllViews()
            ClockUtils.CLOCKS.firstOrNull { it.id == newClockStyle }?.let {
                standIn.addView(LockScreenClockView(context, it))
            }
            measureCoverSoon()
        }
        lockScreen.show(values, extras)
    }

    private fun drawWallpaper() {
        val holder = wallpaper.holder
        if (!holder.surface.isValid) return
        val canvas = holder.lockHardwareCanvas() ?: return
        try {
            drawCropped(canvas)
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }

    private fun drawCropped(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val bitmap = bitmap ?: return
        val scale =
            max(canvas.width / bitmap.width.toFloat(), canvas.height / bitmap.height.toFloat())
        val left = (canvas.width - bitmap.width * scale) / 2
        val top = (canvas.height - bitmap.height * scale) / 2
        val target = RectF(left, top, left + bitmap.width * scale, top + bitmap.height * scale)
        canvas.drawBitmap(bitmap, null, target, paint)
    }

    private companion object {
        const val TAG = "EditorPictureView"
        const val MEASURE_DELAY_MS = 300L
        /** The cover is measured on a smaller picture. */
        const val SMALLER = 4
    }
}
