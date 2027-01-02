/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.os.UserHandle
import android.provider.Settings
import com.android.settingslib.look.SettingsLook

/**
 * Whether the pages show cards and tiles, or the plain rows of the rest of Settings. In the look of
 * another system they always have its rows, so that all pages look the same.
 */
object AeonLabStyle {
    const val KEY_ALL = "aeon_lab_expressive"
    const val KEY_MAIN = "aeon_lab_expressive_main"
    const val KEY_ANDROID_VERSION = "aeon_lab_expressive_android_version"

    /** For the pages inside of the categories. */
    @JvmStatic
    fun isExpressive(context: Context) = isOn(context, KEY_ALL)

    @JvmStatic
    fun isMainPageExpressive(context: Context) = isExpressive(context) || isOn(context, KEY_MAIN)

    /** For the Android version page of About phone, on its own. */
    @JvmStatic
    fun isAndroidVersionExpressive(context: Context) = isOn(context, KEY_ANDROID_VERSION)

    private fun isOn(context: Context, key: String) =
        SettingsLook.of(context) == SettingsLook.STOCK &&
            Settings.System.getIntForUser(
                context.contentResolver, key, 0, UserHandle.USER_CURRENT) != 0
}
