/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments

import android.os.Bundle
import androidx.annotation.StringRes
import androidx.annotation.XmlRes
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import com.android.settings.R
import org.synkaeon.settings.preferences.CategoryHeaderPreference

/**
 * A part of a page that has a link of its own on the start page. The page then only shows the
 * [groups] of that part, under the title of the link. Without a section, such as from a search
 * result, it shows all of them.
 */
enum class PageSection(
    /** The value of the extra [ARGUMENT] in synkaeon_settings.xml. */
    val id: String,
    @XmlRes val page: Int,
    @StringRes val title: Int,
    @StringRes val summary: Int,
    vararg val groups: String,
) {
    COLORS(
        "colors", R.xml.synkaeon_settings_themes,
        R.string.aeonlab_colors_title, R.string.aeonlab_colors_summary,
        "themes_monet_colors_category", "video_wallpaper_category",
    ),
    FONTS(
        "fonts", R.xml.synkaeon_settings_themes,
        R.string.aeonlab_fonts_title, R.string.aeonlab_fonts_summary,
        "themes_fonts_category", "themes_icons_category",
    ),
    MOTION(
        "motion", R.xml.synkaeon_settings_themes,
        R.string.aeonlab_motion_title, R.string.aeonlab_motion_summary,
        "themes_visual_effects_category", "themes_audio_category",
    ),
    LIVE_ACTIVITIES(
        "live", R.xml.synkaeon_settings_status_bar,
        R.string.aeonlab_live_title, R.string.aeonlab_live_summary,
        "status_bar_features_category",
    ),
    GESTURES(
        "gestures", R.xml.synkaeon_settings_miscellaneous,
        R.string.aeonlab_gestures_title, R.string.aeonlab_gestures_summary,
        "miscellaneous_gestures_category",
    ),
    TOOLS(
        "tools", R.xml.synkaeon_settings_miscellaneous,
        R.string.aeonlab_tools_title, R.string.aeonlab_tools_summary,
        "miscellaneous_general_category", "miscellaneous_developer_options_category",
    );

    /** Hides what is not in this section. The page can still find it. */
    fun applyTo(screen: PreferenceScreen) {
        screen.setTitle(title)
        for (i in 0 until screen.preferenceCount) {
            val preference = screen.getPreference(i)
            if (preference is CategoryHeaderPreference) {
                preference.setTitle(title)
                preference.setSummary(summary)
            } else if (preference.key !in groups) {
                preference.isVisible = false
            }
        }
    }

    /** The keys of the options that [screen] shows for this section. */
    fun keysOn(screen: PreferenceScreen): Set<String> {
        val keys = mutableSetOf<String>()
        fun collect(preference: Preference) {
            preference.key?.let { keys += it }
            if (preference !is PreferenceGroup) return
            for (i in 0 until preference.preferenceCount) collect(preference.getPreference(i))
        }
        groups.forEach { key -> screen.findPreference<Preference>(key)?.let(::collect) }
        return keys
    }

    companion object {
        const val ARGUMENT = "aeonlab_section"

        @JvmStatic
        fun of(arguments: Bundle?): PageSection? =
            arguments?.getString(ARGUMENT)?.let { id -> entries.firstOrNull { it.id == id } }
    }
}
