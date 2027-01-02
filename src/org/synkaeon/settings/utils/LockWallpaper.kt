/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.Manifest
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.app.WallpaperManager.SetWallpaperFlags
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import com.android.settings.R
import com.android.settingslib.wallpaper.WallpaperEffectKeys
import com.android.settingslib.wallpaper.WallpaperEffects
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.synkaeon.settings.fragments.lockscreen.editor.LookWallpapers

/** The wallpaper of the lock screen, and what goes together on it. */
object LockWallpaper {
    private const val TAG = "LockWallpaper"
    private const val DELAY_MS = 400L
    private const val SUBJECT = "depth_wallpaper_subject_image_uri"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var separation: Job? = null

    /** Whether a live wallpaper draws itself there, so nothing can be drawn into it. */
    fun isLive(context: Context, @SetWallpaperFlags which: Int): Boolean {
        val manager = WallpaperManager.getInstance(context)
        val shown = if (which == FLAG_LOCK && !hasOwn(manager)) FLAG_SYSTEM else which
        return manager.getWallpaperInfo(shown) != null
    }

    /** Whether the lock screen shows the wallpaper of the home screen. */
    fun isShared(context: Context) = !hasOwn(WallpaperManager.getInstance(context))

    private fun hasOwn(manager: WallpaperManager) = manager.getWallpaperId(FLAG_LOCK) > 0

    fun isDepthOn(context: Context) =
        Settings.System.getIntForUser(
            context.contentResolver, WallpaperEffectKeys.DEPTH_ENABLED, 0,
            UserHandle.USER_CURRENT) != 0

    fun turnDepthOff(context: Context) {
        Settings.System.putIntForUser(
            context.contentResolver, WallpaperEffectKeys.DEPTH_ENABLED, 0, UserHandle.USER_CURRENT)
    }

    /**
     * The depth wallpaper was turned on. It does not go together with glass or a frame, and without
     * a subject it would show nothing, so one is cut out.
     *
     * @return false if that needs the permission for the storage first
     */
    fun onDepthTurnedOn(context: Context): Boolean {
        val resolver = context.contentResolver
        val isCovered =
            listOf(WallpaperEffectKeys.GLASS_LOCK, WallpaperEffectKeys.FRAME_LOCK).filter {
                Settings.Secure.getIntForUser(resolver, it, 0, UserHandle.USER_CURRENT) != 0
            }
        for (key in isCovered) {
            Settings.Secure.putIntForUser(resolver, key, 0, UserHandle.USER_CURRENT)
        }
        if (isCovered.isNotEmpty()) {
            Toast.makeText(context, R.string.wallpaper_glass_is_off_now, Toast.LENGTH_LONG).show()
        }

        val subject = Settings.System.getStringForUser(resolver, SUBJECT, UserHandle.USER_CURRENT)
        val canStore =
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        if (!subject.isNullOrEmpty() || isLive(context, FLAG_LOCK)) return true
        if (!canStore) return false
        try {
            context.startService(
                Intent(context, WallpaperSubjectExtractorService::class.java)
                    .setAction(WallpaperSubjectExtractorService.ACTION_EXTRACT_NOW))
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Cannot cut out the subject", e)
        }
        return true
    }

    /**
     * While both screens share one wallpaper, they also share what is drawn into it. So the lock
     * screen gets a copy once it is to look different. Waits for the last of several changes.
     */
    fun separateIfNeeded(context: Context) {
        val app = context.applicationContext
        separation?.cancel()
        separation = scope.launch {
            delay(DELAY_MS)
            val store = DeviceSettingStore(app)
            if (!needsOwn(app) { store[it] }) return@launch
            try {
                separate(app)
            } catch (e: IOException) {
                Log.w(TAG, "The lock screen gets no wallpaper of its own", e)
            } catch (e: RuntimeException) {
                Log.w(TAG, "The lock screen gets no wallpaper of its own", e)
            }
        }
    }

    /** Whether the settings that [get] reads need two wallpapers where there is only one. */
    fun needsOwn(context: Context, get: (SettingKey) -> String?) =
        isShared(context) && !isLive(context, FLAG_SYSTEM) && differ(get)

    /** The depth wallpaper covers the lock screen with the plain picture, whatever is below. */
    internal fun differ(get: (SettingKey) -> String?): Boolean {
        val depth = get(SettingKey.system(WallpaperEffectKeys.DEPTH_ENABLED))
        if (depth != null && depth != "0") return false
        fun read(isLockScreen: Boolean) =
            WallpaperEffects.read(isLockScreen, isDepthOn = false) {
                get(SettingKey.secure(it))?.toIntOrNull()
            }
        return read(isLockScreen = true) != read(isLockScreen = false)
    }

    /**
     * Sets the wallpaper of the home screen also as an own one of the lock screen. Not for the main
     * thread.
     *
     * @return whether that worked
     * @throws IOException if the wallpaper cannot be read
     */
    fun separate(context: Context): Boolean {
        val wallpapers = LookWallpapers(context)
        val copy = File.createTempFile("lock_wallpaper", null, context.cacheDir)
        try {
            val shared = wallpapers.read(copy)
            return wallpapers.set(shared.copy(sourceId = 0, isShared = false))
        } finally {
            copy.delete()
        }
    }
}
