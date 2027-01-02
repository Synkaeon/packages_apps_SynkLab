/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.preference.Preference
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.wallpaper.WallpaperEffectKeys as Keys
import com.android.settingslib.wallpaper.WallpaperEffects
import org.synkaeon.settings.fragments.AeonLabPageFragment
import org.synkaeon.settings.utils.LockWallpaper
import org.synkaeon.settings.utils.WholeScreen

/**
 * What is drawn into the wallpaper of the lock and of the home screen. SystemUI draws it again when
 * a setting changes.
 */
@SearchIndexable
class Wallpaper : AeonLabPageFragment(), Preference.OnPreferenceChangeListener {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.wallpaper_settings)
        for (key in Keys.ALL) {
            findPreference<Preference>(key)?.onPreferenceChangeListener = this
        }
    }

    override fun onResume() {
        super.onResume()
        // The wallpaper picker and the depth wallpaper are on other pages
        update()
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        val context = requireContext()
        val value = newValue.toString()
        if (preference.key in OF_LOCK_SCREEN && value != "0" && LockWallpaper.isDepthOn(context)) {
            LockWallpaper.turnDepthOff(context)
            Toast.makeText(context, R.string.wallpaper_depth_is_off_now, Toast.LENGTH_LONG).show()
        }
        update(preference.key, value)
        // The new value is stored after this returns
        LockWallpaper.separateIfNeeded(context)
        return true
    }

    /** Shows only what has an effect. [changed] is about to get [newValue]. */
    private fun update(changed: String? = null, newValue: String? = null) {
        val context = requireContext()
        fun valueOf(key: String): Int =
            (if (key == changed) newValue else Settings.Secure.getString(contentResolver, key))
                ?.toIntOrNull() ?: 0
        fun show(key: String, isShown: Boolean) {
            findPreference<Preference>(key)?.isVisible = isShown
        }

        val hasLock = !LockWallpaper.isLive(context, FLAG_LOCK)
        val hasHome = !LockWallpaper.isLive(context, FLAG_SYSTEM)
        show("wallpaper_lock", hasLock)
        show("wallpaper_home", hasHome)
        show("wallpaper_live_note", !hasLock || !hasHome)
        show("wallpaper_depth_note", hasLock && LockWallpaper.isDepthOn(context))
        show("wallpaper_styles_footer", hasLock && hasHome)
        // The photo has its place on an upright phone
        show(Keys.FRAME_LOCK, !WholeScreen.isLarge(context))

        val glass = hasLock && valueOf(Keys.GLASS_LOCK) != 0 ||
            hasHome && valueOf(Keys.GLASS_HOME) != 0
        val effects = setOf(
            if (hasLock) valueOf(Keys.EFFECT_LOCK) else 0,
            if (hasHome) valueOf(Keys.EFFECT_HOME) else 0,
        )
        val numbers = mapOf(
            Keys.GLASS_STRENGTH to glass,
            Keys.VIGNETTE to (WallpaperEffects.EFFECT_VIGNETTE in effects),
            Keys.PIXELATION to (WallpaperEffects.EFFECT_PIXELATION in effects),
            Keys.SATURATION to (WallpaperEffects.EFFECT_SATURATION in effects),
            Keys.POSTERIZE to (WallpaperEffects.EFFECT_POSTERIZE in effects),
        )
        numbers.forEach { (key, isShown) -> show(key, isShown) }
        show("wallpaper_numbers", numbers.values.any { it })
    }

    override fun getMetricsCategory() = MetricsProto.MetricsEvent.AEONLAB

    companion object {
        private val OF_LOCK_SCREEN =
            setOf(Keys.GLASS_LOCK, Keys.FRAME_LOCK, Keys.BLUR_LOCK, Keys.EFFECT_LOCK, Keys.DIM_LOCK)

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.wallpaper_settings)
    }
}
