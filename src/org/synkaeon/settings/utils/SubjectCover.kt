/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.graphics.Bitmap
import android.graphics.Color

/** How much the cut-out subject of a wallpaper covers. Nothing here is for the main thread. */
object SubjectCover {
    private const val MIN_SUBJECT = .01f
    private const val MAX_SUBJECT = .9f
    /** From here on the time is hard to read. */
    private const val MAX_OF_CLOCK = 1 / 3f
    private const val SIDE = 64
    private const val SOLID = 128

    /** The part of the picture that [subject] takes, from 0 to 1. */
    fun ofPicture(subject: Bitmap): Float {
        val small = Bitmap.createScaledBitmap(subject, SIDE, SIDE, true)
        val pixels = alphas(small)
        if (small !== subject) small.recycle()
        return pixels.count { it >= SOLID } / pixels.size.toFloat()
    }

    /** A few loose pixels are no subject, and neither is the whole picture. */
    fun isSubject(part: Float) = part in MIN_SUBJECT..MAX_SUBJECT

    fun hidesClock(part: Float) = part > MAX_OF_CLOCK

    /**
     * The part of the digits that is behind the subject, from 0 to 1.
     *
     * @param clock how solid each pixel of the clock is, from 0 to 255
     * @param subject the same for the subject on the same pixels
     */
    fun ofClock(clock: IntArray, subject: IntArray): Float {
        require(clock.size == subject.size)
        var all = 0
        var covered = 0
        for (i in clock.indices) {
            if (clock[i] < SOLID) continue
            all++
            if (subject[i] >= SOLID) covered++
        }
        return if (all == 0) 0f else covered / all.toFloat()
    }

    fun alphas(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        for (i in pixels.indices) pixels[i] = Color.alpha(pixels[i])
        return pixels
    }
}
