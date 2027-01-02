/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Point
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Size
import androidx.core.graphics.drawable.toBitmap
import com.android.settingslib.wallpaper.GlassPattern
import com.android.settingslib.wallpaper.PhotoFrame
import com.android.settingslib.wallpaper.WallpaperEffects
import com.android.settingslib.wallpaper.WallpaperFrame
import com.android.settingslib.wallpaper.WallpaperGlass
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import org.synkaeon.settings.utils.PortraitSegmenter
import org.synkaeon.settings.utils.SubjectCover

/** What the picture of the editor shows behind and in front of the lock screen. */
class EditorPicture(val wallpaper: Bitmap?, val subject: Bitmap?, val colors: WallpaperColors?)

/** Loads pictures not much larger than they are shown. Nothing here is for the main thread. */
class EditorPictureLoader(private val context: Context) {
    private val manager = WallpaperManager.getInstance(context)

    /**
     * The [wallpaper] of a draft, or the one of now if that is null, with the glass and the frame
     * of [effects].
     */
    fun load(
        wallpaper: LookWallpaper?,
        subject: File?,
        size: Size,
        effects: WallpaperEffects = WallpaperEffects(),
    ): EditorPicture {
        val plain = if (wallpaper != null) ofLook(wallpaper, size) else current(size)
        val bitmap = plain?.let { draw(it, effects, size) }
        return EditorPicture(
            bitmap,
            subject?.let { decodeFile(it, size) },
            bitmap?.let { WallpaperColors.fromBitmap(it) },
        )
    }

    private fun draw(plain: Bitmap, effects: WallpaperEffects, size: Size): Bitmap {
        if (effects.glass == GlassPattern.NONE && effects.frame == PhotoFrame.NONE) return plain
        return try {
            val shown = cropToRatio(plain, size)
            val screen = Size(shown.width, shown.height)
            val glass =
                WallpaperGlass.draw(shown, effects.glass, effects.glassStrength, screen)
            WallpaperFrame.draw(glass, effects.frame, screen, isRtl = false, zoom = 1f)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Cannot draw the glass", e)
            plain
        }
    }

    /**
     * The subject of [wallpaper], to show it before it is applied. Null if there is none. It is as
     * large as [size], which should not be much.
     */
    fun cutOut(wallpaper: LookWallpaper?, size: Size): Bitmap? {
        val plain = (if (wallpaper != null) ofLook(wallpaper, size) else current(size)) ?: return null
        val segmenter = PortraitSegmenter(context)
        try {
            segmenter.init()
            if (!segmenter.isReady()) return null
            return segmenter.segment(cropToRatio(plain, size))?.takeIf {
                SubjectCover.isSubject(SubjectCover.ofPicture(it))
            }
        } finally {
            segmenter.release()
        }
    }

    /** The middle of [bitmap] in the ratio of [size], as the picture of the editor shows it. */
    private fun cropToRatio(bitmap: Bitmap, size: Size): Bitmap {
        val ratio = size.width / size.height.toFloat()
        val width = min(bitmap.width, (bitmap.height * ratio).roundToInt()).coerceAtLeast(1)
        val height = min(bitmap.height, (bitmap.width / ratio).roundToInt()).coerceAtLeast(1)
        return Bitmap.createBitmap(
            bitmap, (bitmap.width - width) / 2, (bitmap.height - height) / 2, width, height)
    }

    fun ofLook(wallpaper: LookWallpaper, size: Size): Bitmap? {
        wallpaper.live?.let { live ->
            val component = ComponentName.unflattenFromString(live.component) ?: return null
            return LookWallpapers(context).infoOf(component)
                ?.loadThumbnail(context.packageManager)?.toBitmapOrNull()
        }
        val crop = wallpaper.crops[
            WallpaperManager.getOrientation(Point(size.width, size.height))]
        return wallpaper.image?.let { decodeFile(it, size, crop) }
    }

    private fun current(size: Size): Bitmap? =
        try {
            val which =
                if (manager.getWallpaperId(WallpaperManager.FLAG_LOCK) > 0) {
                    WallpaperManager.FLAG_LOCK
                } else {
                    WallpaperManager.FLAG_SYSTEM
                }
            val live = manager.getWallpaperInfo(which)
            if (live != null) {
                live.loadThumbnail(context.packageManager)?.toBitmapOrNull()
            } else {
                manager.getWallpaperFile(which)?.use { file ->
                    decode(size, null) {
                        BitmapFactory.decodeFileDescriptor(file.fileDescriptor, null, it)
                    }
                } ?: manager.getDrawable(which)?.toBitmapOrNull()
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Cannot load the wallpaper", e)
            null
        }

    private fun decodeFile(file: File, size: Size, crop: Rect? = null): Bitmap? =
        decode(size, crop) { BitmapFactory.decodeFile(file.path, it) }

    private fun decode(
        size: Size,
        crop: Rect?,
        decoder: (BitmapFactory.Options) -> Bitmap?,
    ): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decoder(options)
        val whole = Rect(0, 0, options.outWidth, options.outHeight)
        if (whole.isEmpty) return null
        val shown = Rect(crop ?: whole)
        if (!shown.intersect(whole)) shown.set(whole)
        var sample = 1
        while (shown.width() / (sample * 2) >= size.width &&
            shown.height() / (sample * 2) >= size.height
        ) {
            sample *= 2
        }
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        val bitmap = decoder(options) ?: return null
        if (shown == whole) return bitmap
        val left = (shown.left / sample).coerceIn(0, bitmap.width - 1)
        val top = (shown.top / sample).coerceIn(0, bitmap.height - 1)
        return Bitmap.createBitmap(
            bitmap, left, top,
            (shown.width() / sample).coerceIn(1, bitmap.width - left),
            (shown.height() / sample).coerceIn(1, bitmap.height - top),
        )
    }

    /** A plain color has no size, so it has no bitmap either. */
    private fun Drawable.toBitmapOrNull(): Bitmap? =
        if (intrinsicWidth > 0 && intrinsicHeight > 0) toBitmap() else null

    private companion object {
        const val TAG = "EditorPicture"
    }
}
