/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.content.Context
import android.hardware.display.AmbientDisplayConfiguration
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import org.synkaeon.settings.preferences.SecureSettingTextPreference

/** The options of the always-on display on the page of the lock screen. */
class AodPreferences(private val context: Context, private val screen: PreferenceScreen) {
    private val config = AmbientDisplayConfiguration(context)
    private val user = UserHandle.myUserId()
    private val showMode: ListPreference = screen.findPreference(KEY_SHOW_MODE)!!
    private val clock: ListPreference = screen.findPreference(KEY_CLOCK)!!
    private val clockColor: Preference = screen.findPreference(KEY_CLOCK_COLOR)!!
    private val showTime: Preference = screen.findPreference(KEY_SHOW_TIME)!!
    private val showCharging: Preference = screen.findPreference(KEY_SHOW_CHARGING)!!
    private val cards: Preference = screen.findPreference(KEY_SHOW_CARDS)!!
    private val text: SecureSettingTextPreference = screen.findPreference(KEY_TEXT)!!
    private val textColorMode: ListPreference = screen.findPreference(KEY_TEXT_COLOR_MODE)!!
    private val textColor: Preference = screen.findPreference(KEY_TEXT_COLOR)!!
    private val textGradientStart: Preference = screen.findPreference(KEY_TEXT_GRADIENT_START)!!
    private val textGradientEnd: Preference = screen.findPreference(KEY_TEXT_GRADIENT_END)!!
    private val music: Preference = screen.findPreference(KEY_SHOW_MUSIC)!!
    private val wallpaper: Preference = screen.findPreference(KEY_WALLPAPER)!!
    private val wallpaperDim: Preference = screen.findPreference(KEY_WALLPAPER_DIM)!!

    init {
        if (!config.alwaysOnAvailable()) {
            for (key in CATEGORIES) screen.removePreferenceRecursively(key)
        } else {
            setUpShowMode()
            setUpClock()
            for (row in listOf(wallpaper, text, textColorMode)) {
                row.setOnPreferenceChangeListener { _, _ ->
                    updateLater()
                    true
                }
            }
        }
    }

    private fun setUpClock() {
        val clocks = ClockUtils.CLOCKS.filter { it.id != GOOGLE_CLOCK }
        val names =
            clocks.map {
                if (it.id in THIN_ON_AOD) context.getString(R.string.aod_clock_saves_power, it.name)
                else it.name
            }
        clock.entries = (listOf(context.getString(R.string.aod_clock_same)) + names).toTypedArray()
        clock.entryValues = (listOf(CLOCK_SAME) + clocks.map { it.id.toString() }).toTypedArray()
    }

    /** Leaves out what the sensors of the device cannot do. */
    private fun setUpShowMode() {
        val modes = buildList {
            add(MODE_ALWAYS to R.string.aod_show_mode_always)
            tapLabel()?.let { add(MODE_TAP to it) }
            if (config.pulseOnNotificationAvailable()) {
                add(MODE_NOTIFICATIONS to R.string.aod_show_mode_notifications)
            }
        }
        showMode.entries = modes.map { context.getString(it.second) }.toTypedArray()
        showMode.entryValues = modes.map { it.first }.toTypedArray()
        showMode.setOnPreferenceChangeListener { _, newValue ->
            when (newValue) {
                MODE_TAP -> enableAnyGesture()
                MODE_NOTIFICATIONS ->
                    if (!config.pulseOnNotificationEnabled(user)) {
                        put(Settings.Secure.DOZE_ENABLED, 1)
                    }
            }
            updateLater()
            true
        }
    }

    /** Other rows depend on a value that is stored after its listener was asked. */
    private fun updateLater() = context.mainExecutor.execute(::update)

    private fun tapLabel(): Int? {
        val canTap = config.tapSensorAvailable() || config.doubleTapSensorAvailable()
        val canLift = config.dozePickupSensorAvailable()
        return when {
            canTap && canLift -> R.string.aod_show_mode_tap_or_lift
            canTap -> R.string.aod_show_mode_tap
            canLift -> R.string.aod_show_mode_lift
            else -> null
        }
    }

    /** Without any of them the display could not be shown anymore. */
    private fun enableAnyGesture() {
        if (
            config.tapGestureEnabled(user) ||
                config.doubleTapGestureEnabled(user) ||
                config.pickupGestureEnabled(user)
        ) {
            return
        }
        if (config.tapSensorAvailable()) put(Settings.Secure.DOZE_TAP_SCREEN_GESTURE, 1)
        if (config.doubleTapSensorAvailable()) put(Settings.Secure.DOZE_DOUBLE_TAP_GESTURE, 1)
        if (config.dozePickupSensorAvailable()) put(Settings.Secure.DOZE_PICK_UP_GESTURE, 1)
    }

    /** The switch and the schedule of the always-on display are on a page of Settings. */
    fun update() {
        if (!config.alwaysOnAvailable()) return
        val isOn =
            config.alwaysOnEnabled(user) ||
                isSet(Settings.Secure.DOZE_ALWAYS_ON_AUTO_MODE) ||
                isSet(Settings.Secure.DOZE_ON_CHARGE)
        for (key in KEYS) screen.findPreference<Preference>(key)?.isEnabled = isOn
        val isForAMoment = isSet(KEY_SHOW_MODE)
        showTime.isEnabled = isOn && isForAMoment
        showCharging.isEnabled = isOn && isForAMoment
        showTime.summary =
            if (isForAMoment) "%s" else context.getString(R.string.aod_show_time_always)
        showMode.summary = if (isOn) "%s" else context.getString(R.string.aod_is_off)

        val hasWallpaper = isSet(KEY_WALLPAPER)
        wallpaperDim.isEnabled = isOn && hasWallpaper
        wallpaperDim.summary =
            if (hasWallpaper) "%s" else context.getString(R.string.aod_wallpaper_dim_needs_wallpaper)

        // The colors of a text that is not there would do nothing.
        val hasText = text.text.isNotBlank()
        textColorMode.isVisible = hasText
        textColor.isVisible = hasText && textColorMode.value == TEXT_COLOR_OWN
        textGradientStart.isVisible = hasText && textColorMode.value == TEXT_COLOR_GRADIENT
        textGradientEnd.isVisible = textGradientStart.isVisible

        val isMusicAllowed =
            isSet(Settings.Secure.MEDIA_CONTROLS_LOCK_SCREEN, default = 1) &&
                isSet(Settings.Secure.LOCK_SCREEN_SHOW_NOTIFICATIONS, default = 1) &&
                isSet(Settings.Secure.LOCK_SCREEN_ALLOW_PRIVATE_NOTIFICATIONS)
        music.isEnabled = isOn && isMusicAllowed
        music.summary =
            context.getString(
                if (isMusicAllowed) R.string.aod_show_music_summary
                else R.string.aod_show_music_hidden
            )

        // Google's clock has its own look there.
        val hasOwnClock = isSet(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE)
        clock.isEnabled = isOn && hasOwnClock
        clockColor.isEnabled = isOn && hasOwnClock
        val hasCards = !hasOwnClock && isSet(KEY_SMARTSPACE, default = 1)
        cards.isEnabled = isOn && hasCards
        cards.summary =
            context.getString(
                if (hasCards) R.string.aod_show_cards_summary
                else R.string.aod_show_cards_needs_smartspace
            )
        clock.summary = if (hasOwnClock) "%s" else context.getString(R.string.aod_clock_needs_style)
    }

    private fun isSet(key: String, default: Int = 0) =
        Settings.Secure.getIntForUser(context.contentResolver, key, default, user) != 0

    private fun put(key: String, value: Int) {
        Settings.Secure.putIntForUser(context.contentResolver, key, value, user)
    }

    companion object {
        private val CATEGORIES = listOf("aod_category", "aod_look_category", "aod_items_category")
        private const val KEY_SHOW_MODE = "doze_always_on_show_mode"
        private const val KEY_CLOCK = "aod_clock_style"
        private const val KEY_CLOCK_COLOR = "aod_clock_color"
        private const val KEY_BATTERY_SAVER = "doze_always_on_battery_saver"
        private const val KEY_BRIGHTNESS = "doze_brightness"
        /** In another group of the page. */
        private const val KEY_WALLPAPER = "doze_always_on_wallpaper_enabled"
        private const val KEY_WALLPAPER_DIM = "doze_always_on_wallpaper_dim"
        private const val KEY_SHOW_TIME = "doze_always_on_show_time"
        private const val KEY_SHOW_CHARGING = "doze_always_on_show_charging"
        private const val KEY_CLOCK_SIZE = "aod_clock_size"
        private const val KEY_SHOW_DATE = "aod_show_date"
        private const val KEY_SMARTSPACE = "lockscreen_smartspace_enabled"
        private const val KEY_SHOW_CARDS = "aod_show_cards"
        private const val KEY_SHOW_NOTIFICATION_ICONS = "aod_show_notification_icons"
        private const val KEY_SHOW_BATTERY = "aod_show_battery"
        private const val KEY_TEXT = "aod_text"
        private const val KEY_TEXT_COLOR_MODE = "aod_text_color_mode"
        private const val KEY_TEXT_COLOR = "aod_text_color"
        private const val KEY_TEXT_GRADIENT_START = "aod_text_gradient_start"
        private const val KEY_TEXT_GRADIENT_END = "aod_text_gradient_end"
        private const val KEY_SHOW_ALARM = "aod_show_alarm"
        private const val KEY_SHOW_MUSIC = "aod_show_music"

        // The values of AodShowMode in SystemUI
        private const val MODE_ALWAYS = "0"
        private const val MODE_TAP = "1"
        private const val MODE_NOTIFICATIONS = "2"

        // The values of AodText in SystemUI
        private const val TEXT_COLOR_OWN = "1"
        private const val TEXT_COLOR_GRADIENT = "2"

        private const val GOOGLE_CLOCK = 0
        private const val CLOCK_SAME = "-1"

        /** The layouts of these have thinner digits or an outline for the always-on display. */
        private val THIN_ON_AOD = setOf(45, 84, 85) + (93..105)

        private val KEYS =
            listOf(
                KEY_SHOW_MODE,
                KEY_CLOCK,
                KEY_CLOCK_COLOR,
                KEY_BATTERY_SAVER,
                KEY_BRIGHTNESS,
                KEY_WALLPAPER_DIM,
                KEY_SHOW_TIME,
                KEY_SHOW_CHARGING,
                KEY_CLOCK_SIZE,
                KEY_SHOW_DATE,
                KEY_SHOW_CARDS,
                KEY_SHOW_NOTIFICATION_ICONS,
                KEY_SHOW_BATTERY,
                KEY_TEXT,
                KEY_TEXT_COLOR_MODE,
                KEY_TEXT_COLOR,
                KEY_TEXT_GRADIENT_START,
                KEY_TEXT_GRADIENT_END,
                KEY_SHOW_ALARM,
                KEY_SHOW_MUSIC,
            )

        /** Only there for some texts, and their titles alone say little. */
        private val TEXT_COLORS =
            listOf(KEY_TEXT_COLOR, KEY_TEXT_GRADIENT_START, KEY_TEXT_GRADIENT_END)

        /** What the search in Settings must not find on this device. */
        @JvmStatic
        fun nonIndexableKeys(context: Context): List<String> =
            if (AmbientDisplayConfiguration(context).alwaysOnAvailable()) TEXT_COLORS
            else CATEGORIES + KEYS
    }
}
