/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.provider.Settings
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import com.android.settings.R
import com.android.settingslib.wallpaper.WallpaperEffectKeys
import com.android.settingslib.wallpaper.WallpaperEffects
import org.synkaeon.settings.utils.SettingKey

/** Gives the value that the picture of the editor shows, or null if the setting has none. */
typealias ValueOf = (SettingKey) -> String?

/** One control of a tab, with the [default] that applies while the setting has no value. */
sealed class EditorOption(
    val key: SettingKey,
    @StringRes val title: Int,
    val default: String,
    private val shownIf: ValueOf.() -> Boolean,
) {
    fun isShown(valueOf: ValueOf) = valueOf.shownIf()

    class Toggle(
        key: SettingKey,
        @StringRes title: Int,
        @StringRes val summary: Int,
        default: String = "0",
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)

    class Choice(
        key: SettingKey,
        @StringRes title: Int,
        @ArrayRes val entries: Int,
        @ArrayRes val values: Int,
        default: String = "0",
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)

    class Number(
        key: SettingKey,
        @StringRes title: Int,
        val range: IntRange,
        val unit: String,
        default: String,
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)

    class Text(
        key: SettingKey,
        @StringRes title: Int,
        /** Stands below the title while there is no text. */
        @StringRes val summary: Int,
        val maxLength: Int,
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default = "", shownIf)

    class Color(
        key: SettingKey,
        @StringRes title: Int,
        default: String = "-1",
        shownIf: ValueOf.() -> Boolean = { true },
    ) : EditorOption(key, title, default, shownIf)
}

/**
 * The controls of the tabs. A line in [NOTIFICATIONS] or [AOD] is all that a new setting needs: the
 * tab shows it and the looks hold it. The pages behind "More options" have the rest.
 */
object EditorOptions {
    val CLOCK_STYLE = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE)
    /** The clock of Google that is shown while there is none of ours. */
    val CLOCK_FACE = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_FACE)
    val CLOCK_COLOR_MODE = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_COLOR_MODE)
    val CLOCK_IS_LARGE = SettingKey.secure(Settings.Secure.LOCKSCREEN_USE_DOUBLE_LINE_CLOCK)
    val WIDGETS_ENABLED = SettingKey.system("lockscreen_widgets_enabled")
    val WIDGETS_STYLE = SettingKey.system("lockscreen_widgets_style")
    val BIG_WIDGETS = SettingKey.system("lockscreen_widgets")
    val SMALL_WIDGETS = SettingKey.system("lockscreen_widgets_extras")
    val SHORTCUT_STYLE = SettingKey.secure("lockscreen_shortcut_style")
    val DEPTH_ENABLED = SettingKey.system("depth_wallpaper_enabled")
    val DEPTH_OPACITY = SettingKey.system("depth_wallpaper_opacity")
    val DEPTH_ON_AOD = SettingKey.system("depth_wallpaper_aod")
    val GLASS_LOCK = SettingKey.secure(WallpaperEffectKeys.GLASS_LOCK)
    val GLASS_HOME = SettingKey.secure(WallpaperEffectKeys.GLASS_HOME)
    val GLASS_STRENGTH = SettingKey.secure(WallpaperEffectKeys.GLASS_STRENGTH)
    val FRAME = SettingKey.secure(WallpaperEffectKeys.FRAME_LOCK)

    private val GRADIENT = SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_GRADIENT_ENABLED)
    private val AOD_WALLPAPER =
        SettingKey.secure(Settings.Secure.DOZE_ALWAYS_ON_WALLPAPER_ENABLED)
    private val INFO_WIDGETS = SettingKey.system("lockscreen_info_widgets_enabled")

    private fun ValueOf.hasAodText(colorMode: String? = null) =
        !invoke(AOD_TEXT).isNullOrBlank() &&
            (colorMode == null || invoke(AOD_TEXT_COLOR_MODE) == colorMode)

    private fun ValueOf.isOn(key: SettingKey) = invoke(key).let { it != null && it != "0" }

    /** Ours have the options, those of Google are set in their picker. */
    private fun ValueOf.hasOurClock() = isOn(CLOCK_STYLE)

    val CLOCK = listOf(
        EditorOption.Choice(
            CLOCK_COLOR_MODE, R.string.lockscreen_custom_clock_color_mode_title,
            R.array.lockscreen_clock_color_entries, R.array.lockscreen_clock_color_values,
            default = "auto") { hasOurClock() },
        EditorOption.Color(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_CUSTOM_COLOR),
            R.string.custom_color) { hasOurClock() && invoke(CLOCK_COLOR_MODE) == "custom" },
        EditorOption.Toggle(
            GRADIENT, R.string.lockscreen_custom_clock_gradient_enabled_title,
            R.string.lockscreen_custom_clock_gradient_enabled_summary) { hasOurClock() },
        EditorOption.Color(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_GRADIENT_COLOR_START),
            R.string.lockscreen_custom_clock_gradient_start_title,
            default = 0xFF00E5FF.toInt().toString()) { hasOurClock() && isOn(GRADIENT) },
        EditorOption.Color(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_GRADIENT_COLOR_END),
            R.string.lockscreen_custom_clock_gradient_end_title,
            default = 0xFFFF2DAA.toInt().toString()) { hasOurClock() && isOn(GRADIENT) },
        EditorOption.Number(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_SIZE),
            R.string.clock_size_title, 50..150, "%", default = "100") { hasOurClock() },
        EditorOption.Number(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_OPACITY),
            R.string.lockscreen_custom_clock_opacity_title, 10..100, "%",
            default = "100") { hasOurClock() },
        EditorOption.Toggle(
            CLOCK_IS_LARGE, R.string.lockscreen_custom_clock_dynamic_size_title,
            R.string.lockscreen_custom_clock_dynamic_size_summary, default = "1"),
    )

    val WIDGETS = listOf(
        EditorOption.Toggle(
            WIDGETS_ENABLED, R.string.lockscreen_widgets_enabled_title,
            R.string.lockscreen_widgets_enabled_summary),
        EditorOption.Choice(
            WIDGETS_STYLE, R.string.lockscreen_widgets_style_title,
            R.array.lockscreen_widgets_style_entries,
            R.array.lockscreen_widgets_style_values) { isOn(WIDGETS_ENABLED) },
        EditorOption.Number(
            SettingKey.system("lockscreen_widgets_transparency"),
            R.string.lockscreen_widgets_transparency_title, 0..100, "%",
            default = "30") { isOn(WIDGETS_ENABLED) && invoke(WIDGETS_STYLE) in setOf("2", "3") },
        EditorOption.Toggle(
            INFO_WIDGETS, R.string.lockscreen_display_widgets_title,
            R.string.lockscreen_display_widgets_summary) { isOn(WIDGETS_ENABLED) },
    )

    val SHORTCUTS = listOf(
        EditorOption.Choice(
            SHORTCUT_STYLE, R.string.lockscreen_shortcut_style_title,
            R.array.lockscreen_shortcut_style_entries, R.array.lockscreen_shortcut_style_values),
    )

    val GLASS = listOf(
        EditorOption.Choice(
            GLASS_LOCK, R.string.wallpaper_glass_title,
            R.array.wallpaper_glass_entries, R.array.wallpaper_glass_values),
        EditorOption.Number(
            GLASS_STRENGTH,
            R.string.wallpaper_glass_strength_title, 0..100, "%",
            default = WallpaperEffects.DEFAULT_GLASS_STRENGTH.toString()) {
            isOn(GLASS_LOCK) || isOn(GLASS_HOME)
        },
        EditorOption.Choice(
            GLASS_HOME, R.string.wallpaper_glass_home_title,
            R.array.wallpaper_glass_entries, R.array.wallpaper_glass_values) {
            isOn(GLASS_LOCK) || isOn(GLASS_HOME)
        },
        EditorOption.Choice(
            FRAME, R.string.wallpaper_frame_title,
            R.array.wallpaper_frame_entries, R.array.wallpaper_frame_values),
    )

    val DEPTH = listOf(
        EditorOption.Toggle(
            DEPTH_ENABLED, R.string.depthwall_wallpaper_enabled_title,
            R.string.lock_editor_depth_summary),
        EditorOption.Number(
            DEPTH_OPACITY, R.string.depthwall_wallpaper_opacity_title, 1..100, "%",
            default = "100") { isOn(DEPTH_ENABLED) },
        EditorOption.Toggle(
            DEPTH_ON_AOD, R.string.depthwall_aod_title, R.string.depthwall_aod_summary) {
            isOn(DEPTH_ENABLED) && isOn(AOD_WALLPAPER)
        },
    )

    val NOTIFICATIONS = listOf<EditorOption>(
        EditorOption.Choice(
            SettingKey.secure("lockscreen_notification_layout"),
            R.string.lockscreen_notification_layout_title,
            R.array.lockscreen_notification_layout_entries,
            R.array.lockscreen_notification_layout_values),
        EditorOption.Toggle(
            SettingKey.secure("notification_row_transparency_lockscreen"),
            R.string.notification_row_transparency_lockscreen_title,
            R.string.notification_row_transparency_lockscreen_summary, default = "1"),
    )

    private val AOD_SHOW_MODE = SettingKey.secure("doze_always_on_show_mode")
    private val AOD_TEXT = SettingKey.secure("aod_text")
    private val AOD_TEXT_COLOR_MODE = SettingKey.secure("aod_text_color_mode")
    private val SMARTSPACE = SettingKey.secure("lockscreen_smartspace_enabled")

    val AOD = listOf<EditorOption>(
        EditorOption.Choice(
            AOD_SHOW_MODE, R.string.aod_show_mode_title,
            R.array.aod_show_mode_entries, R.array.aod_show_mode_values),
        EditorOption.Choice(
            SettingKey.secure("doze_always_on_show_time"), R.string.aod_show_time_title,
            R.array.aod_show_time_entries, R.array.aod_show_time_values,
            default = "10") { isOn(AOD_SHOW_MODE) },
        EditorOption.Toggle(
            SettingKey.secure("doze_always_on_show_charging"), R.string.aod_show_charging_title,
            R.string.aod_show_charging_summary) { isOn(AOD_SHOW_MODE) },
        EditorOption.Toggle(
            SettingKey.secure("aod_clock_color"), R.string.aod_clock_color_title,
            R.string.aod_clock_color_summary) { hasOurClock() },
        EditorOption.Number(
            SettingKey.secure("aod_clock_size"), R.string.aod_clock_size_title, 50..100, "%",
            default = "100"),
        EditorOption.Choice(
            SettingKey.system("doze_brightness"), R.string.aod_screen_brightness_title,
            R.array.aod_screen_brightness_entries, R.array.aod_screen_brightness_values,
            default = "-1"),
        EditorOption.Toggle(
            AOD_WALLPAPER, R.string.ambient_wallpaper_title,
            R.string.doze_always_on_wallpaper_summary),
        EditorOption.Choice(
            SettingKey.secure("doze_always_on_wallpaper_dim"), R.string.aod_wallpaper_dim_title,
            R.array.aod_wallpaper_dim_entries, R.array.aod_wallpaper_dim_values,
            default = "-1") { isOn(AOD_WALLPAPER) },
        EditorOption.Toggle(
            SettingKey.system("custom_aod_image_enabled"),
            R.string.lockscreen_custom_image_enabled_title,
            R.string.lockscreen_custom_image_summary) { hasOurClock() },
        EditorOption.Toggle(
            SettingKey.secure("aod_show_date"), R.string.aod_show_date_title,
            R.string.aod_show_date_summary, default = "1"),
        EditorOption.Toggle(
            SettingKey.secure("aod_show_cards"), R.string.aod_show_cards_title,
            R.string.aod_show_cards_summary, default = "1") {
                !hasOurClock() && invoke(SMARTSPACE) != "0" },
        EditorOption.Toggle(
            SettingKey.secure("aod_show_notification_icons"),
            R.string.aod_show_notification_icons_title,
            R.string.aod_show_notification_icons_summary, default = "1"),
        EditorOption.Toggle(
            SettingKey.secure("aod_show_battery"), R.string.aod_show_battery_title,
            R.string.aod_show_battery_summary, default = "1"),
        EditorOption.Text(
            AOD_TEXT, R.string.aod_text_title, R.string.aod_text_summary, maxLength = 50),
        EditorOption.Choice(
            AOD_TEXT_COLOR_MODE, R.string.aod_text_color_mode_title,
            R.array.aod_text_color_mode_entries,
            R.array.aod_text_color_mode_values) { hasAodText() },
        EditorOption.Color(
            SettingKey.secure("aod_text_color"), R.string.custom_color) { hasAodText("1") },
        EditorOption.Color(
            SettingKey.secure("aod_text_gradient_start"),
            R.string.lockscreen_custom_clock_gradient_start_title,
            default = 0xFF00E5FF.toInt().toString()) { hasAodText("2") },
        EditorOption.Color(
            SettingKey.secure("aod_text_gradient_end"),
            R.string.lockscreen_custom_clock_gradient_end_title,
            default = 0xFFFF2DAA.toInt().toString()) { hasAodText("2") },
        EditorOption.Toggle(
            SettingKey.secure("aod_show_alarm"), R.string.aod_show_alarm_title,
            R.string.aod_show_alarm_summary),
        EditorOption.Toggle(
            SettingKey.secure("aod_show_music"), R.string.aod_show_music_title,
            R.string.aod_show_music_summary),
    )
}
